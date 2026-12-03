-- HU-103 | Solo metadatos. No consulta reportes. Ejecutar después del 02.
-- El editor SQL solo muestra el resultado de la ÚLTIMA sentencia: este script es un único SELECT.
-- Esperado: una fila con security_definer = true, configuracion con search_path="",
-- ejecuta_anon = false, ejecuta_authenticated = true, ejecuta_public = false,
-- devuelve_exacto = true y todo_ok = true. politicas_select es informativa: solo deben figurar las de
-- moderación (este change no agrega ninguna política SELECT a moderation_reports).
-- Si todo_ok = false, detener y revisar.
BEGIN TRANSACTION READ ONLY;

WITH f AS (
    SELECT p.oid, p.prosecdef, p.proconfig, pg_get_function_result(p.oid) AS devuelve
    FROM pg_proc AS p
    WHERE p.oid = 'public.get_my_reports()'::regprocedure
),
c AS (
    SELECT
        f.*,
        has_function_privilege('anon', f.oid, 'EXECUTE') AS ejecuta_anon,
        has_function_privilege('authenticated', f.oid, 'EXECUTE') AS ejecuta_authenticated,
        EXISTS (
            SELECT 1 FROM pg_proc AS p2, aclexplode(COALESCE(p2.proacl, acldefault('f', p2.proowner))) AS a
            WHERE p2.oid = f.oid AND a.grantee = 0 AND a.privilege_type = 'EXECUTE'
        ) AS ejecuta_public,
        f.devuelve = 'TABLE(id uuid, target_type text, target_label text, reason text, public_status text, created_at timestamp with time zone)'
            AS devuelve_exacto,
        (
            SELECT string_agg(policyname, ', ' ORDER BY policyname)
            FROM pg_policies
            WHERE schemaname = 'public' AND tablename = 'moderation_reports' AND cmd = 'SELECT'
        ) AS politicas_select
    FROM f
)
SELECT
    c.oid::regprocedure AS firma,
    c.devuelve,
    c.prosecdef AS security_definer,
    c.proconfig AS configuracion,
    c.ejecuta_anon,
    c.ejecuta_authenticated,
    c.ejecuta_public,
    c.devuelve_exacto,
    c.politicas_select,
    (
        c.prosecdef
        AND c.proconfig::text LIKE '%search_path=%'
        AND NOT c.ejecuta_anon
        AND c.ejecuta_authenticated
        AND NOT c.ejecuta_public
        AND c.devuelve_exacto
    ) AS todo_ok
FROM c;

COMMIT;
