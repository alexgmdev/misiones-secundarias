-- HU-069 | Solo metadatos. Esperado: RLS activo, PK/FK/CHECK validados,
-- lectura propia y ninguna escritura directa por los roles cliente.
-- La función devuelve boolean, la ejecuta authenticated y no la ejecuta anon.
BEGIN TRANSACTION READ ONLY;

WITH tabla AS (
    SELECT oid, relrowsecurity AS rls_activo
    FROM pg_class WHERE oid = 'public.mission_strike_appeals'::regclass
),
restricciones AS (
    SELECT conname AS nombre, convalidated AS validada, pg_get_constraintdef(oid) AS definicion
    FROM pg_constraint WHERE conrelid = (SELECT oid FROM tabla)
),
permisos AS (
    SELECT roles.rol,
           has_any_column_privilege(roles.rol, t.oid, 'SELECT') AS lectura,
           has_any_column_privilege(roles.rol, t.oid, 'INSERT') AS insercion,
           has_any_column_privilege(roles.rol, t.oid, 'UPDATE') AS actualizacion,
           has_table_privilege(roles.rol, t.oid, 'DELETE') AS borrado,
           has_table_privilege(roles.rol, t.oid, 'TRUNCATE') AS truncado,
           has_table_privilege(roles.rol, t.oid, 'TRIGGER') AS crear_trigger
    FROM tabla AS t
    CROSS JOIN (VALUES ('anon'), ('authenticated')) AS roles(rol)
),
rutina AS (
    SELECT p.oid::regprocedure AS firma, p.prosecdef AS security_definer,
           p.proconfig AS configuracion, pg_get_function_result(p.oid) AS devuelve,
           has_function_privilege('anon', p.oid, 'EXECUTE') AS ejecuta_anon,
           has_function_privilege('authenticated', p.oid, 'EXECUTE') AS ejecuta_authenticated
    FROM pg_proc AS p
    WHERE p.oid = 'public.submit_mission_strike_appeal(uuid,text)'::regprocedure
)
SELECT
    t.rls_activo,
    (SELECT jsonb_agg(to_jsonb(k) ORDER BY k.nombre) FROM restricciones AS k) AS restricciones,
    (SELECT jsonb_agg(to_jsonb(p) ORDER BY p.rol) FROM permisos AS p) AS permisos,
    (SELECT to_jsonb(f) FROM rutina AS f) AS rutina,
    (SELECT jsonb_agg(to_jsonb(p)) FROM pg_policies AS p
     WHERE p.schemaname = 'public' AND p.tablename = 'mission_strike_appeals') AS politicas
FROM tabla AS t;

COMMIT;
-- Probar aparte con sesiones reales: propio, ajeno, texto vacío,
-- reintento/concurrencia y conservación del strike original.
