-- Diagnóstico previo de ubicación exacta. Solo consulta metadatos.
-- Define si la ubicación y el punto de encuentro se pueden conceder
-- mediante un contrato específico sin romper la vista ni la edición.
BEGIN TRANSACTION READ ONLY;

WITH relations AS (
    SELECT c.oid, c.relname, c.reloptions, c.relrowsecurity
    FROM pg_class AS c
    JOIN pg_namespace AS n ON n.oid = c.relnamespace
    WHERE n.nspname = 'public' AND c.relname IN ('missions', 'public_missions')
), access_by_column AS (
    SELECT r.relname AS relacion,
           roles.rol,
           a.attname AS columna,
           format_type(a.atttypid, a.atttypmod) AS tipo,
           has_table_privilege(roles.rol, r.oid, 'SELECT') AS select_tabla,
           has_column_privilege(roles.rol, r.oid, a.attnum, 'SELECT') AS select_columna
    FROM relations AS r
    JOIN pg_attribute AS a ON a.attrelid = r.oid AND a.attnum > 0 AND NOT a.attisdropped
    CROSS JOIN (VALUES ('anon'), ('authenticated')) AS roles(rol)
    WHERE a.attname IN ('location', 'meeting_point')
), policies AS (
    SELECT policyname, roles, cmd, qual, with_check
    FROM pg_policies
    WHERE schemaname = 'public' AND tablename = 'missions' AND cmd IN ('SELECT', 'ALL')
), location_routines AS (
    SELECT p.oid::regprocedure::text AS firma,
           pg_get_function_result(p.oid) AS resultado,
           has_function_privilege('authenticated', p.oid, 'EXECUTE') AS ejecuta_authenticated
    FROM pg_proc AS p
    JOIN pg_namespace AS n ON n.oid = p.pronamespace
    WHERE n.nspname = 'public'
      AND p.prokind = 'f'
      AND p.proname ~* '(location|meeting|coordinate|ubicacion)'
)
SELECT
    (SELECT pg_get_viewdef(r.oid, true) FROM relations AS r WHERE r.relname = 'public_missions') AS vista,
    (SELECT r.reloptions FROM relations AS r WHERE r.relname = 'public_missions') AS opciones_vista,
    (SELECT r.relrowsecurity FROM relations AS r WHERE r.relname = 'missions') AS rls_missions,
    COALESCE((SELECT jsonb_agg(to_jsonb(a) ORDER BY a.relacion, a.rol, a.columna) FROM access_by_column AS a), '[]'::jsonb)
        AS permisos,
    COALESCE((SELECT jsonb_agg(to_jsonb(p) ORDER BY p.policyname) FROM policies AS p), '[]'::jsonb)
        AS politicas,
    COALESCE((SELECT jsonb_agg(to_jsonb(f) ORDER BY f.firma) FROM location_routines AS f), '[]'::jsonb)
        AS rutinas_candidatas,
    (SELECT e.extnamespace::regnamespace::text FROM pg_extension AS e WHERE e.extname = 'postgis') AS esquema_postgis;

COMMIT;
