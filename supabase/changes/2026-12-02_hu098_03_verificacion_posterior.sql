-- HU-098 | Solo metadatos. No consulta reportes.
-- Esperado: devuelve uuid, security_definer = true, configuracion con search_path="",
-- ejecuta_anon = false, ejecuta_authenticated = true, indice_unico_parcial = true.
BEGIN TRANSACTION READ ONLY;

SELECT
    p.oid::regprocedure AS firma,
    pg_get_userbyid(p.proowner) AS propietario,
    pg_get_function_result(p.oid) AS devuelve,
    p.prosecdef AS security_definer,
    p.proconfig AS configuracion,
    has_function_privilege('anon', p.oid, 'EXECUTE') AS ejecuta_anon,
    has_function_privilege('authenticated', p.oid, 'EXECUTE') AS ejecuta_authenticated,
    (
        SELECT i.indisunique AND i.indpred IS NOT NULL
        FROM pg_index AS i
        WHERE i.indexrelid = to_regclass('public.moderation_reports_open_unique')
    ) AS indice_unico_parcial,
    (
        SELECT pg_get_indexdef(i.indexrelid)
        FROM pg_index AS i
        WHERE i.indexrelid = to_regclass('public.moderation_reports_open_unique')
    ) AS definicion_indice
FROM pg_proc AS p
WHERE p.oid = 'public.submit_moderation_report(text,uuid,text,text)'::regprocedure;

-- La política de INSERT existente se conserva (no se revoca en HU-098).
SELECT policyname, cmd FROM pg_policies
WHERE schemaname = 'public' AND tablename = 'moderation_reports'
ORDER BY policyname;

COMMIT;
-- Detener si el resultado difiere, en especial si anon puede ejecutar la función.
