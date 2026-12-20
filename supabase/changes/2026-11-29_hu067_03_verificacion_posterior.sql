-- HU-067 | Verificación posterior de estructura y permisos. Solo metadatos.
-- Esperado: dos relaciones con RLS activo y sin políticas de acceso directo,
-- dos RPC SECURITY DEFINER con search_path vacío y ejecución autenticada.
-- No se consultan valores de códigos ni datos de participantes.
BEGIN TRANSACTION READ ONLY;

WITH relaciones AS (
    SELECT c.oid, c.relname AS tabla, c.relrowsecurity AS rls_activo,
           pg_get_userbyid(c.relowner) AS propietario
    FROM pg_class AS c
    WHERE c.oid IN ('public.mission_completion_codes'::regclass,
                    'public.mission_participation_verifications'::regclass)
),
restricciones AS (
    SELECT r.tabla, k.conname AS restriccion, k.convalidated AS validada,
           pg_get_constraintdef(k.oid) AS definicion
    FROM relaciones AS r JOIN pg_constraint AS k ON k.conrelid = r.oid
),
permisos AS (
    SELECT r.tabla, roles.rol,
           has_any_column_privilege(roles.rol, r.oid, 'SELECT') AS lectura,
           has_any_column_privilege(roles.rol, r.oid, 'INSERT') AS insercion,
           has_any_column_privilege(roles.rol, r.oid, 'UPDATE') AS actualizacion,
           has_table_privilege(roles.rol, r.oid, 'DELETE') AS borrado,
           has_table_privilege(roles.rol, r.oid, 'TRUNCATE') AS truncado,
           has_table_privilege(roles.rol, r.oid, 'TRIGGER') AS puede_crear_trigger
    FROM relaciones AS r
    CROSS JOIN (VALUES ('anon'), ('authenticated')) AS roles(rol)
),
rutinas AS (
    SELECT p.oid::regprocedure AS firma,
           pg_get_function_result(p.oid) AS devuelve,
           pg_get_userbyid(p.proowner) AS propietario,
           p.prosecdef AS security_definer,
           p.proconfig AS configuracion,
           has_function_privilege('anon', p.oid, 'EXECUTE') AS ejecuta_anon,
           has_function_privilege('authenticated', p.oid, 'EXECUTE') AS ejecuta_authenticated
    FROM pg_proc AS p
    WHERE p.oid IN ('public.issue_mission_completion_code(uuid)'::regprocedure,
                    'public.verify_mission_participation(uuid,text)'::regprocedure)
)
SELECT
    (SELECT jsonb_agg(to_jsonb(r) - 'oid' ORDER BY r.tabla) FROM relaciones AS r) AS relaciones,
    (SELECT jsonb_agg(to_jsonb(k) ORDER BY k.tabla, k.restriccion) FROM restricciones AS k) AS restricciones,
    (SELECT jsonb_agg(to_jsonb(p) ORDER BY p.tabla, p.rol) FROM permisos AS p) AS permisos_directos,
    (SELECT jsonb_agg(to_jsonb(f) ORDER BY f.firma::text) FROM rutinas AS f) AS rutinas,
    (
        SELECT count(*) FROM pg_policies
        WHERE schemaname = 'public'
          AND tablename IN ('mission_completion_codes', 'mission_participation_verifications')
    ) AS politicas_directas;

COMMIT;
-- Detener si falta un objeto o algún permiso directo es TRUE.
-- La autorización funcional se comprueba aparte con sesiones reales.
