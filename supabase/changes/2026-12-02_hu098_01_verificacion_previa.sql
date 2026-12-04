-- HU-098 | Solo lectura. Ejecutar antes del 02.
-- Esperado: check_target_type_ok = true, indice_existe = false, funcion_existe = false
-- y ninguna fila en duplicados_abiertos. Si hay duplicados abiertos, el 02 aborta:
-- resolverlos o desestimarlos antes de continuar.
BEGIN TRANSACTION READ ONLY;

SELECT
    to_regclass('public.moderation_reports') IS NOT NULL AS tabla_existe,
    EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'public.moderation_reports'::regclass
          AND contype = 'c'
          AND pg_get_constraintdef(oid) LIKE '%target_type%'
          AND pg_get_constraintdef(oid) LIKE '%Misión%'
          AND pg_get_constraintdef(oid) LIKE '%Usuario%'
    ) AS check_target_type_ok,
    to_regclass('public.moderation_reports_open_unique') IS NOT NULL AS indice_existe,
    to_regprocedure('public.submit_moderation_report(text,uuid,text,text)') IS NOT NULL AS funcion_existe;

SELECT reporter_id, target_type, target_id, count(*) AS abiertos, array_agg(id ORDER BY created_at) AS reportes
FROM public.moderation_reports
WHERE status IN ('Pendiente', 'En revisión')
GROUP BY reporter_id, target_type, target_id
HAVING count(*) > 1;

COMMIT;
