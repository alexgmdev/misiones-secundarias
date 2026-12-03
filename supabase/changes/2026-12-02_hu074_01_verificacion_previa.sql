-- HU-074 | Solo lectura. Ejecutar antes del 02.
-- El editor SQL solo muestra el resultado de la ÚLTIMA sentencia: este script es un único SELECT.
-- Compara la BD real con lo inspeccionado el 2026-12-02: CHECK applications_status_check con los 4 estados
-- actuales (sin 'Abandonado'), trigger enforce_application_client_write con su salvaguarda
-- current_user NOT IN ('authenticated','anon'), grants por columna de authenticated sobre applications
-- (INSERT mission_id,solver_id; UPDATE arrived_at,is_on_way,status), resolve_mission_surrender y is_active_account.
-- Esperado: todas las columnas en true salvo tabla_nueva_libre/funcion_nueva_libre que también deben ser true
-- (no existen aún) y listo_para_migrar = true. Si listo_para_migrar = false, no continuar.
BEGIN TRANSACTION READ ONLY;

WITH chk AS (
    SELECT pg_get_constraintdef(c.oid) AS def
    FROM pg_constraint AS c
    WHERE c.conrelid = 'public.applications'::regclass
      AND c.conname = 'applications_status_check'
),
grants AS (
    SELECT
        (
            SELECT string_agg(column_name, ',' ORDER BY column_name)
            FROM information_schema.column_privileges
            WHERE table_schema = 'public' AND table_name = 'applications'
              AND grantee = 'authenticated' AND privilege_type = 'INSERT'
        ) AS insert_cols,
        (
            SELECT string_agg(column_name, ',' ORDER BY column_name)
            FROM information_schema.column_privileges
            WHERE table_schema = 'public' AND table_name = 'applications'
              AND grantee = 'authenticated' AND privilege_type = 'UPDATE'
        ) AS update_cols
),
c AS (
    SELECT
        (
            SELECT def LIKE '%Postulado%' AND def LIKE '%Aceptado%' AND def LIKE '%Rechazado%'
                AND def LIKE '%Cancelada por moderación%' AND def NOT LIKE '%Abandonado%'
            FROM chk
        ) AS check_actual_ok,
        (
            SELECT p.prosrc LIKE '%current_user NOT IN (''authenticated'',''anon'')%'
                OR p.prosrc LIKE '%current_user NOT IN (''authenticated'', ''anon'')%'
            FROM pg_proc AS p
            WHERE p.oid = to_regprocedure('public.enforce_application_client_write()')
        ) AS trigger_guarda_ok,
        (SELECT insert_cols = 'mission_id,solver_id' AND update_cols = 'arrived_at,is_on_way,status' FROM grants) AS grants_ok,
        (
            SELECT p.prosrc LIKE '%a.status = ''Aceptado''%'
            FROM pg_proc AS p
            WHERE p.oid = to_regprocedure('public.resolve_mission_surrender()')
        ) AS rendicion_cuenta_aceptados,
        to_regprocedure('public.is_active_account()') IS NOT NULL AS is_active_account_existe,
        to_regclass('public.user_notifications') IS NOT NULL AS notificaciones_existe,
        to_regclass('public.mission_surrender_requests') IS NOT NULL AS solicitudes_rendicion_existe,
        to_regclass('public.mission_abandonments') IS NULL AS tabla_nueva_libre,
        to_regprocedure('public.abandon_mission(uuid)') IS NULL AS funcion_nueva_libre
)
SELECT
    c.*,
    COALESCE(
        c.check_actual_ok AND c.trigger_guarda_ok AND c.grants_ok AND c.rendicion_cuenta_aceptados
        AND c.is_active_account_existe AND c.notificaciones_existe AND c.solicitudes_rendicion_existe
        AND c.tabla_nueva_libre AND c.funcion_nueva_libre,
        false
    ) AS listo_para_migrar
FROM c;

COMMIT;
