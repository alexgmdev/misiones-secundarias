-- HU-095 | Verifica seguridad, calendario y agregados sin modificar filas.
-- Las identidades se simulan solo en esta transacción del editor.
-- Esperado: sin RLS parcial, ejecución solo autenticada y pruebas en true.
-- Si no existe un perfil para una prueba, su resultado queda pendiente.
BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ READ ONLY;

DO $verify$
DECLARE
    moderator_id uuid;
    regular_id uuid;
    selected_month date;
    current_month date := date_trunc('month', now() AT TIME ZONE 'America/Bogota')::date;
BEGIN
    SELECT p.id INTO moderator_id FROM public.profiles AS p WHERE p.role = 'moderator' LIMIT 1;
    SELECT p.id INTO regular_id FROM public.profiles AS p WHERE p.role IS DISTINCT FROM 'moderator' LIMIT 1;

    PERFORM set_config('request.jwt.claim.sub', '', true);
    PERFORM set_config('request.jwt.claims', '{}', true);
    BEGIN
        PERFORM 1 FROM public.get_mission_activity_by_day(current_month);
        RAISE EXCEPTION 'HU-095: la llamada sin identidad fue aceptada';
    EXCEPTION WHEN insufficient_privilege THEN
        PERFORM set_config('hu095.sin_identidad_denegada', 'true', true);
    END;

    IF regular_id IS NOT NULL THEN
        PERFORM set_config('request.jwt.claim.sub', regular_id::text, true);
        PERFORM set_config('request.jwt.claims', json_build_object('sub', regular_id)::text, true);
        BEGIN
            PERFORM 1 FROM public.get_mission_activity_by_day(current_month);
            RAISE EXCEPTION 'HU-095: un perfil sin rol moderator obtuvo los totales';
        EXCEPTION WHEN insufficient_privilege THEN
            PERFORM set_config('hu095.rol_ajeno_denegado', 'true', true);
        END;
    END IF;

    IF moderator_id IS NULL THEN
        RETURN;
    END IF;

    PERFORM set_config('request.jwt.claim.sub', moderator_id::text, true);
    PERFORM set_config('request.jwt.claims', json_build_object('sub', moderator_id)::text, true);

    BEGIN
        PERFORM 1 FROM public.get_mission_activity_by_day(current_month + 1);
        RAISE EXCEPTION 'HU-095: se aceptó un día que no inicia el mes';
    EXCEPTION WHEN invalid_parameter_value THEN
        PERFORM set_config('hu095.parametro_invalido_denegado', 'true', true);
    END;

    -- Comparación independiente con eventos reales usando fechas locales.
    -- Febrero de 2024 verifica los 29 días, aunque no haya registros históricos.
    FOR selected_month IN SELECT DISTINCT month_start
        FROM (VALUES (current_month), (date '2024-02-01')) AS examples(month_start)
    LOOP
        IF EXISTS (
            WITH events AS (
                SELECT (m.created_at AT TIME ZONE 'America/Bogota')::date AS day, true AS created
                FROM public.missions AS m WHERE m.created_at IS NOT NULL
                UNION ALL
                SELECT (t.completed_at AT TIME ZONE 'America/Bogota')::date, false
                FROM public.mission_lifecycle_times AS t WHERE t.completed_at IS NOT NULL
            ), expected AS (
                SELECT calendar.day::date AS day,
                       count(*) FILTER (WHERE e.created) AS created_count,
                       count(*) FILTER (WHERE NOT e.created) AS completed_count
                FROM generate_series(
                    selected_month::timestamp,
                    selected_month + interval '1 month' - interval '1 day',
                    interval '1 day'
                ) AS calendar(day)
                LEFT JOIN events AS e ON e.day = calendar.day::date
                GROUP BY calendar.day
            ), actual AS (
                SELECT * FROM public.get_mission_activity_by_day(selected_month)
            )
            SELECT 1
            FROM expected AS e
            FULL JOIN actual AS a ON a.activity_date = e.day
            WHERE e.day IS NULL OR a.activity_date IS NULL
               OR e.created_count IS DISTINCT FROM a.created_count
               OR e.completed_count IS DISTINCT FROM a.completed_count
        ) THEN
            RAISE EXCEPTION 'HU-095: los totales no coinciden para %', selected_month;
        END IF;
    END LOOP;

    IF (SELECT count(*) FROM public.get_mission_activity_by_day(date '2024-02-01')) <> 29 THEN
        RAISE EXCEPTION 'HU-095: el mes bisiesto no devolvió 29 filas';
    END IF;

    PERFORM set_config('hu095.series_conciliadas', 'true', true);
END;
$verify$;

SELECT p.oid::regprocedure AS rutina,
       pg_get_userbyid(p.proowner) AS propietario,
       pg_get_function_result(p.oid) AS resultado,
       p.prosecdef AS security_definer,
       p.provolatile = 's' AS estable,
       p.proconfig AS configuracion,
       has_function_privilege('anon', p.oid, 'EXECUTE') AS ejecuta_anon,
       has_function_privilege('authenticated', p.oid, 'EXECUTE') AS ejecuta_authenticated,
       NOT has_any_column_privilege('anon', 'public.mission_lifecycle_times', 'SELECT')
       AND NOT has_any_column_privilege('authenticated', 'public.mission_lifecycle_times', 'SELECT')
           AS marcas_privadas,
       coalesce(nullif(current_setting('hu095.sin_identidad_denegada', true), ''), 'pendiente')
           AS sin_identidad_denegada,
       coalesce(nullif(current_setting('hu095.rol_ajeno_denegado', true), ''), 'pendiente')
           AS rol_ajeno_denegado,
       coalesce(nullif(current_setting('hu095.parametro_invalido_denegado', true), ''), 'pendiente')
           AS parametro_invalido_denegado,
       coalesce(nullif(current_setting('hu095.series_conciliadas', true), ''), 'pendiente')
           AS series_conciliadas
FROM pg_proc AS p
WHERE p.oid = 'public.get_mission_activity_by_day(date)'::regprocedure;

-- Descarta las identidades simuladas y toda configuración local.
ROLLBACK;
