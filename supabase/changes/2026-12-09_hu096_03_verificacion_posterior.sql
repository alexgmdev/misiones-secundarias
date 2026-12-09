-- HU-096 | Verificación de solo lectura. Las identidades simuladas son locales.
-- Esperado: anon no ejecuta, authenticated puede llamar y la RPC autoriza según el perfil.
BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ READ ONLY;

DO $verify$
DECLARE
    moderator_id uuid;
    regular_id uuid;
    actual jsonb;
    expected_total bigint;
BEGIN
    -- Prueba el criterio de normalización sin insertar misiones ficticias.
    IF (
        SELECT jsonb_object_agg(category_key, occurrences)
        FROM (
            SELECT coalesce(lower(nullif(regexp_replace(value,
                       '^[[:space:]]+|[[:space:]]+$', '', 'g'), '')), '<nula>')
                   COLLATE pg_catalog."C" AS category_key,
                   count(*) AS occurrences
            FROM (VALUES ('  Social '), ('SOCIAL'), (' Ecológica'), ('ECOLÓGICA '),
                         ('Ecologica'), ('Sin categoría'), (E' \t\n '), (NULL)) AS examples(value)
            GROUP BY 1
        ) AS normalized
    ) IS DISTINCT FROM
        '{"social":2,"ecológica":2,"ecologica":1,"sin categoría":1,"<nula>":2}'::jsonb THEN
        RAISE EXCEPTION 'HU-096: la normalización local no coincide con el criterio aprobado';
    END IF;
    PERFORM set_config('hu096.normalizacion_verificada', 'true', true);

    SELECT p.id INTO moderator_id FROM public.profiles AS p WHERE p.role = 'moderator' LIMIT 1;
    SELECT p.id INTO regular_id FROM public.profiles AS p WHERE p.role IS DISTINCT FROM 'moderator' LIMIT 1;

    PERFORM set_config('request.jwt.claim.sub', '', true);
    PERFORM set_config('request.jwt.claims', '{}', true);
    BEGIN
        PERFORM public.get_mission_category_distribution();
        RAISE EXCEPTION 'HU-096: la llamada sin identidad fue aceptada';
    EXCEPTION WHEN insufficient_privilege THEN
        PERFORM set_config('hu096.sin_identidad_denegada', 'true', true);
    END;

    IF regular_id IS NOT NULL THEN
        PERFORM set_config('request.jwt.claim.sub', regular_id::text, true);
        PERFORM set_config('request.jwt.claims', json_build_object('sub', regular_id)::text, true);
        BEGIN
            PERFORM public.get_mission_category_distribution();
            RAISE EXCEPTION 'HU-096: un perfil sin rol moderator obtuvo la distribución';
        EXCEPTION WHEN insufficient_privilege THEN
            PERFORM set_config('hu096.rol_ajeno_denegado', 'true', true);
        END;
    END IF;

    IF moderator_id IS NULL THEN
        RETURN;
    END IF;

    PERFORM set_config('request.jwt.claim.sub', moderator_id::text, true);
    PERFORM set_config('request.jwt.claims', json_build_object('sub', moderator_id)::text, true);
    actual := public.get_mission_category_distribution();

    SELECT count(*) INTO expected_total FROM public.missions;
    IF (actual ->> 'total_missions')::bigint IS DISTINCT FROM expected_total
       OR jsonb_typeof(actual -> 'categories') IS DISTINCT FROM 'array' THEN
        RAISE EXCEPTION 'HU-096: el total global o el contrato del arreglo difiere';
    END IF;

    -- Contrasta cada grupo y la suma con todos los registros, incluidos borradores.
    IF EXISTS (
        WITH expected AS (
            SELECT lower(nullif(regexp_replace(regexp_replace(m.category,
                       '^[[:space:]]+', ''), '[[:space:]]+$', ''), ''))
                   COLLATE pg_catalog."C" AS category_key,
                   count(*) AS mission_count
            FROM public.missions AS m
            GROUP BY 1
        ), reported AS (
            SELECT lower(item.category) COLLATE pg_catalog."C" AS category_key, item.mission_count
            FROM jsonb_to_recordset(actual -> 'categories') AS item(category text, mission_count bigint)
        )
        (SELECT * FROM expected EXCEPT ALL SELECT * FROM reported)
        UNION ALL
        (SELECT * FROM reported EXCEPT ALL SELECT * FROM expected)
    ) OR (
        SELECT coalesce(sum(item.mission_count), 0)
        FROM jsonb_to_recordset(actual -> 'categories') AS item(mission_count bigint)
    ) IS DISTINCT FROM expected_total THEN
        RAISE EXCEPTION 'HU-096: la distribución no coincide con el conteo de control';
    END IF;

    PERFORM set_config('hu096.distribucion_conciliada', 'true', true);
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
       coalesce(nullif(current_setting('hu096.normalizacion_verificada', true), ''), 'pendiente')
           AS normalizacion_verificada,
       coalesce(nullif(current_setting('hu096.sin_identidad_denegada', true), ''), 'pendiente')
           AS sin_identidad_denegada,
       coalesce(nullif(current_setting('hu096.rol_ajeno_denegado', true), ''), 'pendiente')
           AS rol_ajeno_denegado,
       coalesce(nullif(current_setting('hu096.distribucion_conciliada', true), ''), 'pendiente')
           AS distribucion_conciliada
FROM pg_proc AS p
WHERE p.oid = 'public.get_mission_category_distribution()'::regprocedure;

-- Descarta la configuración local de la sesión de verificación.
ROLLBACK;
