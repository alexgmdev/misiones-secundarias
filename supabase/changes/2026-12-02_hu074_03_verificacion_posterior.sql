-- HU-074 | Solo metadatos. No consulta datos de usuarios. Ejecutar después del 02.
-- El editor SQL solo muestra el resultado de la ÚLTIMA sentencia: este script es un único SELECT.
-- Esperado: una fila con todo_ok = true. Si todo_ok = false, detener y revisar cada columna.
-- Los grants por columna de applications deben seguir siendo exactamente los que verifican hu048/hu067/hu068
-- (INSERT mission_id,solver_id; UPDATE arrived_at,is_on_way,status): este change no los modifica.
BEGIN TRANSACTION READ ONLY;

WITH f AS (
    SELECT p.oid, p.prosecdef, p.proconfig, pg_get_function_result(p.oid) AS devuelve
    FROM pg_proc AS p
    WHERE p.oid = to_regprocedure('public.abandon_mission(uuid)')
),
fx AS (
    SELECT
        f.*,
        has_function_privilege('anon', f.oid, 'EXECUTE') AS ejecuta_anon,
        has_function_privilege('authenticated', f.oid, 'EXECUTE') AS ejecuta_authenticated,
        EXISTS (
            SELECT 1 FROM pg_proc AS p2, aclexplode(COALESCE(p2.proacl, acldefault('f', p2.proowner))) AS a
            WHERE p2.oid = f.oid AND a.grantee = 0 AND a.privilege_type = 'EXECUTE'
        ) AS ejecuta_public
    FROM f
),
c AS (
    SELECT
        (
            SELECT pg_get_constraintdef(c.oid) LIKE '%Abandonado%' AND pg_get_constraintdef(c.oid) LIKE '%Cancelada por moderación%'
                AND pg_get_constraintdef(c.oid) LIKE '%Postulado%' AND pg_get_constraintdef(c.oid) LIKE '%Aceptado%'
                AND pg_get_constraintdef(c.oid) LIKE '%Rechazado%'
            FROM pg_constraint AS c
            WHERE c.conrelid = 'public.applications'::regclass AND c.conname = 'applications_status_check'
        ) AS check_ok,
        to_regclass('public.mission_abandonments') IS NOT NULL AS tabla_existe,
        COALESCE((SELECT relrowsecurity FROM pg_class WHERE oid = to_regclass('public.mission_abandonments')), false) AS rls_activa,
        EXISTS (
            SELECT 1 FROM pg_policies
            WHERE schemaname = 'public' AND tablename = 'mission_abandonments'
              AND policyname = 'active_account_required_mission_abandonments' AND permissive = 'RESTRICTIVE'
        ) AS politica_cuenta_activa,
        (
            SELECT count(*) = 2 FROM pg_policies
            WHERE schemaname = 'public' AND tablename = 'mission_abandonments'
        ) AS dos_politicas,
        (
            SELECT string_agg(DISTINCT privilege_type, ',' ORDER BY privilege_type)
            FROM information_schema.table_privileges
            WHERE table_schema = 'public' AND table_name = 'mission_abandonments'
              AND grantee IN ('anon', 'authenticated', 'PUBLIC')
        ) AS privilegios_clientes,
        (
            SELECT count(*) = 0 FROM information_schema.table_privileges
            WHERE table_schema = 'public' AND table_name = 'mission_abandonments'
              AND grantee IN ('anon', 'PUBLIC')
        ) AS anon_sin_privilegios,
        (
            SELECT string_agg(column_name, ',' ORDER BY column_name)
            FROM information_schema.column_privileges
            WHERE table_schema = 'public' AND table_name = 'applications'
              AND grantee = 'authenticated' AND privilege_type = 'INSERT'
        ) = 'mission_id,solver_id' AS grants_insert_applications_intactos,
        (
            SELECT string_agg(column_name, ',' ORDER BY column_name)
            FROM information_schema.column_privileges
            WHERE table_schema = 'public' AND table_name = 'applications'
              AND grantee = 'authenticated' AND privilege_type = 'UPDATE'
        ) = 'arrived_at,is_on_way,status' AS grants_update_applications_intactos,
        fx.prosecdef AS security_definer,
        fx.proconfig AS configuracion,
        fx.devuelve,
        fx.ejecuta_anon,
        fx.ejecuta_authenticated,
        fx.ejecuta_public
    FROM fx
)
SELECT
    c.*,
    COALESCE(
        c.check_ok AND c.tabla_existe AND c.rls_activa AND c.politica_cuenta_activa AND c.dos_politicas
        AND c.privilegios_clientes = 'SELECT' AND c.anon_sin_privilegios
        AND c.grants_insert_applications_intactos AND c.grants_update_applications_intactos
        AND c.security_definer AND c.configuracion::text LIKE '%search_path=%'
        AND c.devuelve = 'void'
        AND NOT c.ejecuta_anon AND c.ejecuta_authenticated AND NOT c.ejecuta_public,
        false
    ) AS todo_ok
FROM c;

COMMIT;
