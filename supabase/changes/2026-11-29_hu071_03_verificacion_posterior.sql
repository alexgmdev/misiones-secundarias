-- HU-071 | Solo metadatos. No consulta reflexiones ni acreditaciones.
-- Esperado: RLS activo y política HU-071 restrictiva de INSERT autenticado;
-- políticas previas de SELECT e INSERT conservadas; no UPDATE ni DELETE cliente.
-- La RPC devuelve boolean, ejecutable por authenticated y denegada a anon.
BEGIN TRANSACTION READ ONLY;

WITH politicas AS (
    SELECT policyname, permissive, roles, cmd, qual, with_check
    FROM pg_policies
    WHERE schemaname = 'public' AND tablename = 'mission_logbooks'
),
permisos AS (
    SELECT roles.rol,
           has_any_column_privilege(roles.rol, 'public.mission_logbooks', 'SELECT') AS lectura,
           has_any_column_privilege(roles.rol, 'public.mission_logbooks', 'INSERT') AS insercion,
           has_any_column_privilege(roles.rol, 'public.mission_logbooks', 'UPDATE') AS actualizacion,
           has_table_privilege(roles.rol, 'public.mission_logbooks', 'DELETE') AS borrado,
           has_table_privilege(roles.rol, 'public.mission_logbooks', 'TRUNCATE') AS truncado,
           has_table_privilege(roles.rol, 'public.mission_logbooks', 'TRIGGER') AS puede_crear_trigger
    FROM (VALUES ('anon'), ('authenticated')) AS roles(rol)
),
rutina AS (
    SELECT p.oid::regprocedure AS firma,
           pg_get_userbyid(p.proowner) AS propietario,
           pg_get_function_result(p.oid) AS devuelve, p.prosecdef AS security_definer,
           p.proconfig AS configuracion,
           has_function_privilege('anon', p.oid, 'EXECUTE') AS ejecuta_anon,
           has_function_privilege('authenticated', p.oid, 'EXECUTE') AS ejecuta_authenticated
    FROM pg_proc AS p
    WHERE p.oid = 'public.has_mission_participation_verification(uuid)'::regprocedure
)
SELECT
    c.relrowsecurity AS rls_activo,
    (SELECT jsonb_agg(to_jsonb(p) ORDER BY p.policyname) FROM politicas AS p) AS politicas,
    (SELECT jsonb_agg(to_jsonb(p) ORDER BY p.rol) FROM permisos AS p) AS permisos,
    (SELECT to_jsonb(f) FROM rutina AS f) AS rutina
FROM pg_class AS c
WHERE c.oid = 'public.mission_logbooks'::regclass;

COMMIT;
-- Detener si el resultado difiere, en especial si cambia la lectura existente
-- o se agrega un permiso de actualización, borrado o administración.
