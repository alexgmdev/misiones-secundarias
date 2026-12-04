-- HU-073 | Solo lectura. Ejecutar antes del 02.
-- El editor SQL solo muestra el resultado de la ÚLTIMA sentencia: este script es un único SELECT.
-- Verifica los prerrequisitos (profiles.role con 'moderator', missions, applications, user_notifications,
-- is_active_account) y que los objetos nuevos aún no existen.
-- Esperado: todas las columnas en true y listo_para_migrar = true. Si listo_para_migrar = false, no continuar.
BEGIN TRANSACTION READ ONLY;

WITH c AS (
    SELECT
        to_regclass('public.profiles') IS NOT NULL AS profiles_existe,
        to_regclass('public.missions') IS NOT NULL AS missions_existe,
        to_regclass('public.applications') IS NOT NULL AS applications_existe,
        to_regclass('public.user_notifications') IS NOT NULL AS notificaciones_existe,
        to_regprocedure('public.is_active_account()') IS NOT NULL AS is_active_account_existe,
        EXISTS (
            SELECT 1 FROM pg_constraint AS k
            WHERE k.conrelid = to_regclass('public.profiles') AND k.contype = 'c'
              AND pg_get_constraintdef(k.oid) LIKE '%moderator%'
        ) AS rol_moderator_existe,
        to_regclass('public.mission_panic_alerts') IS NULL AS tabla_nueva_libre,
        to_regprocedure('public.send_panic_alert(uuid,double precision,double precision,real)') IS NULL AS send_libre,
        to_regprocedure('public.get_open_panic_alerts()') IS NULL AS get_libre
)
SELECT
    c.*,
    COALESCE(
        c.profiles_existe AND c.missions_existe AND c.applications_existe AND c.notificaciones_existe
        AND c.is_active_account_existe AND c.rol_moderator_existe
        AND c.tabla_nueva_libre AND c.send_libre AND c.get_libre,
        false
    ) AS listo_para_migrar
FROM c;

COMMIT;
