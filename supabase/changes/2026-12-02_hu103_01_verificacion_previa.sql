-- HU-103 | Solo lectura. Ejecutar antes del 02.
-- El editor SQL solo muestra el resultado de la ÚLTIMA sentencia: este script es un único SELECT.
-- Esperado: tabla_existe = true, is_active_account_existe = true, funcion_existe = false,
-- columnas_ok = true (id, reporter_id, target_type, target_id, reason, status, created_at en moderation_reports)
-- y listo_para_migrar = true. Si listo_para_migrar = false, no continuar.
BEGIN TRANSACTION READ ONLY;

SELECT
    to_regclass('public.moderation_reports') IS NOT NULL AS tabla_existe,
    to_regprocedure('public.is_active_account()') IS NOT NULL AS is_active_account_existe,
    to_regprocedure('public.get_my_reports()') IS NOT NULL AS funcion_existe,
    (
        SELECT count(*) = 7
        FROM information_schema.columns
        WHERE table_schema = 'public'
          AND table_name = 'moderation_reports'
          AND column_name IN ('id', 'reporter_id', 'target_type', 'target_id', 'reason', 'status', 'created_at')
    ) AS columnas_ok,
    (
        to_regclass('public.moderation_reports') IS NOT NULL
        AND to_regprocedure('public.is_active_account()') IS NOT NULL
        AND to_regprocedure('public.get_my_reports()') IS NULL
    ) AS listo_para_migrar;

COMMIT;
