-- HU-097 | Verificación de solo lectura. Las identidades simuladas son locales.
-- Esperado: ejecución anónima deshabilitada y pruebas en true.
BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ READ ONLY;

DO $verify$
DECLARE
    moderator_id uuid;
    regular_id uuid;
    month_b date := date_trunc('month', now() AT TIME ZONE 'America/Bogota')::date;
    month_a date := (month_b - interval '1 month')::date;
    pair record;
    expected jsonb;
    actual jsonb;
BEGIN
    -- Verifica los casos de frontera en la zona local sin insertar datos ficticios.
    IF EXISTS (
        SELECT 1
        FROM (VALUES
            (timestamptz '2026-01-01 04:59:59+00', date '2025-12-01'),
            (timestamptz '2026-01-01 05:00:00+00', date '2026-01-01'),
            (timestamptz '2024-03-01 04:59:59+00', date '2024-02-01'),
            (timestamptz '2024-03-01 05:00:00+00', date '2024-03-01')
        ) AS examples(instant, expected_month)
        WHERE date_trunc('month', examples.instant AT TIME ZONE 'America/Bogota')::date
              IS DISTINCT FROM examples.expected_month
    ) THEN
        RAISE EXCEPTION 'HU-097: los límites mensuales no coinciden con el calendario de Bogotá';
    END IF;
    PERFORM set_config('hu097.limites_bogota_verificados', 'true', true);

    SELECT p.id INTO moderator_id FROM public.profiles AS p WHERE p.role = 'moderator' LIMIT 1;
    SELECT p.id INTO regular_id FROM public.profiles AS p WHERE p.role IS DISTINCT FROM 'moderator' LIMIT 1;

    PERFORM set_config('request.jwt.claim.sub', '', true);
    PERFORM set_config('request.jwt.claims', '{}', true);
    BEGIN
        PERFORM public.get_operational_metrics_comparison(month_a, month_b);
        RAISE EXCEPTION 'HU-097: la llamada sin identidad fue aceptada';
    EXCEPTION WHEN insufficient_privilege THEN
        PERFORM set_config('hu097.sin_identidad_denegada', 'true', true);
    END;

    IF regular_id IS NOT NULL THEN
        PERFORM set_config('request.jwt.claim.sub', regular_id::text, true);
        PERFORM set_config('request.jwt.claims', json_build_object('sub', regular_id)::text, true);
        BEGIN
            PERFORM public.get_operational_metrics_comparison(month_a, month_b);
            RAISE EXCEPTION 'HU-097: un perfil sin rol moderator obtuvo los totales';
        EXCEPTION WHEN insufficient_privilege THEN
            PERFORM set_config('hu097.rol_ajeno_denegado', 'true', true);
        END;
    END IF;

    IF moderator_id IS NULL THEN
        RETURN;
    END IF;

    PERFORM set_config('request.jwt.claim.sub', moderator_id::text, true);
    PERFORM set_config('request.jwt.claims', json_build_object('sub', moderator_id)::text, true);

    FOR pair IN SELECT * FROM (VALUES
        (NULL::date, month_b),
        (month_a, date 'infinity'),
        (month_a + 1, month_b),
        (month_a, month_b + 1)
    ) AS invalid_periods(a, b)
    LOOP
        BEGIN
            PERFORM public.get_operational_metrics_comparison(pair.a, pair.b);
            RAISE EXCEPTION 'HU-097: se aceptó un período inválido';
        EXCEPTION WHEN invalid_parameter_value THEN
            NULL;
        END;
    END LOOP;
    PERFORM set_config('hu097.parametros_invalidos_denegados', 'true', true);

    -- Control independiente que agrupa cada registro por su fecha local.
    -- Incluye meses adyacentes, inversión de A/B, meses iguales y cambio de año.
    FOR pair IN SELECT * FROM (VALUES
        (month_a, month_b),
        (month_b, month_a),
        (month_b, month_b),
        (date '2025-12-01', date '2026-01-01')
    ) AS periods(a, b)
    LOOP
        WITH mission_months AS (
            SELECT date_trunc('month', m.created_at AT TIME ZONE 'America/Bogota')::date AS month_start
            FROM public.missions AS m
        ), user_months AS (
            SELECT date_trunc('month', p.created_at AT TIME ZONE 'America/Bogota')::date AS month_start
            FROM public.profiles AS p
        ), mission_counts AS (
            SELECT count(*) FILTER (WHERE month_start = pair.a) AS a,
                   count(*) FILTER (WHERE month_start = pair.b) AS b
            FROM mission_months
        ), user_counts AS (
            SELECT count(*) FILTER (WHERE month_start = pair.a) AS a,
                   count(*) FILTER (WHERE month_start = pair.b) AS b
            FROM user_months
        )
        SELECT jsonb_build_object('missions_a', m.a, 'missions_b', m.b, 'users_a', u.a, 'users_b', u.b)
        INTO expected
        FROM mission_counts AS m
        CROSS JOIN user_counts AS u;

        actual := public.get_operational_metrics_comparison(pair.a, pair.b);
        IF actual IS DISTINCT FROM expected THEN
            RAISE EXCEPTION 'HU-097: los conteos difieren para los meses % y %', pair.a, pair.b;
        END IF;
    END LOOP;
    PERFORM set_config('hu097.comparaciones_conciliadas', 'true', true);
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
       coalesce(nullif(current_setting('hu097.limites_bogota_verificados', true), ''), 'pendiente')
           AS limites_bogota_verificados,
       coalesce(nullif(current_setting('hu097.sin_identidad_denegada', true), ''), 'pendiente')
           AS sin_identidad_denegada,
       coalesce(nullif(current_setting('hu097.rol_ajeno_denegado', true), ''), 'pendiente')
           AS rol_ajeno_denegado,
       coalesce(nullif(current_setting('hu097.parametros_invalidos_denegados', true), ''), 'pendiente')
           AS parametros_invalidos_denegados,
       coalesce(nullif(current_setting('hu097.comparaciones_conciliadas', true), ''), 'pendiente')
           AS comparaciones_conciliadas
FROM pg_proc AS p
WHERE p.oid = 'public.get_operational_metrics_comparison(date,date)'::regprocedure;

-- Descarta las identidades simuladas y la configuración local.
ROLLBACK;
