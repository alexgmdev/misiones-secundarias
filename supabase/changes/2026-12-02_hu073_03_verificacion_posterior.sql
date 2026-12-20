-- HU-073 | Solo metadatos. No consulta datos de usuarios. Ejecutar después del 02.
-- El editor SQL solo muestra el resultado de la ÚLTIMA sentencia: este script es un único SELECT.
-- Esperado: una fila con todo_ok = true. Si todo_ok = false, detener y revisar cada columna.
BEGIN TRANSACTION READ ONLY;

WITH fs AS (
    SELECT p.oid, p.prosecdef, p.proconfig, pg_get_function_result(p.oid) AS devuelve
    FROM pg_proc AS p
    WHERE p.oid = to_regprocedure('public.send_panic_alert(uuid,double precision,double precision,real)')
),
fg AS (
    SELECT p.oid, p.prosecdef, p.proconfig
    FROM pg_proc AS p
    WHERE p.oid = to_regprocedure('public.get_open_panic_alerts()')
),
c AS (
    SELECT
        to_regclass('public.mission_panic_alerts') IS NOT NULL AS tabla_existe,
        COALESCE((SELECT relrowsecurity FROM pg_class WHERE oid = to_regclass('public.mission_panic_alerts')), false) AS rls_activa,
        EXISTS (
            SELECT 1 FROM pg_policies
            WHERE schemaname = 'public' AND tablename = 'mission_panic_alerts'
              AND policyname = 'active_account_required_mission_panic_alerts' AND permissive = 'RESTRICTIVE'
        ) AS politica_cuenta_activa,
        (
            SELECT count(*) = 3 FROM pg_policies
            WHERE schemaname = 'public' AND tablename = 'mission_panic_alerts'
        ) AS tres_politicas,
        (
            SELECT string_agg(DISTINCT privilege_type, ',' ORDER BY privilege_type)
            FROM information_schema.table_privileges
            WHERE table_schema = 'public' AND table_name = 'mission_panic_alerts'
              AND grantee IN ('anon', 'authenticated', 'PUBLIC')
        ) AS privilegios_clientes,
        (
            SELECT count(*) = 0 FROM information_schema.table_privileges
            WHERE table_schema = 'public' AND table_name = 'mission_panic_alerts'
              AND grantee IN ('anon', 'PUBLIC')
        ) AS anon_sin_privilegios,
        (
            SELECT count(*) = 3 FROM pg_constraint
            WHERE conrelid = to_regclass('public.mission_panic_alerts') AND contype = 'c'
              AND conname IN ('mission_panic_alerts_lat_range', 'mission_panic_alerts_lon_range', 'mission_panic_alerts_coords_pair')
        ) AS checks_coordenadas,
        to_regclass('public.mission_panic_alerts_status_created_idx') IS NOT NULL AS indice_existe,
        COALESCE((SELECT fs.prosecdef AND fs.proconfig::text LIKE '%search_path=%' AND fs.devuelve = 'uuid' FROM fs), false) AS send_definer_ok,
        COALESCE((SELECT fg.prosecdef AND fg.proconfig::text LIKE '%search_path=%' FROM fg), false) AS get_definer_ok,
        COALESCE((
            SELECT has_function_privilege('authenticated', fs.oid, 'EXECUTE')
                AND NOT has_function_privilege('anon', fs.oid, 'EXECUTE')
                AND NOT EXISTS (
                    SELECT 1 FROM pg_proc AS p2, aclexplode(COALESCE(p2.proacl, acldefault('f', p2.proowner))) AS a
                    WHERE p2.oid = fs.oid AND a.grantee = 0 AND a.privilege_type = 'EXECUTE'
                )
            FROM fs
        ), false) AS send_privilegios_ok,
        COALESCE((
            SELECT has_function_privilege('authenticated', fg.oid, 'EXECUTE')
                AND NOT has_function_privilege('anon', fg.oid, 'EXECUTE')
                AND NOT EXISTS (
                    SELECT 1 FROM pg_proc AS p2, aclexplode(COALESCE(p2.proacl, acldefault('f', p2.proowner))) AS a
                    WHERE p2.oid = fg.oid AND a.grantee = 0 AND a.privilege_type = 'EXECUTE'
                )
            FROM fg
        ), false) AS get_privilegios_ok
)
SELECT
    c.*,
    COALESCE(
        c.tabla_existe AND c.rls_activa AND c.politica_cuenta_activa AND c.tres_politicas
        AND c.privilegios_clientes = 'SELECT' AND c.anon_sin_privilegios AND c.checks_coordenadas AND c.indice_existe
        AND c.send_definer_ok AND c.get_definer_ok AND c.send_privilegios_ok AND c.get_privilegios_ok,
        false
    ) AS todo_ok
FROM c;

COMMIT;
