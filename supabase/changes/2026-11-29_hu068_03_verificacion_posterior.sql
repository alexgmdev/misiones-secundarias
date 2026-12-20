-- HU-068 | Solo metadatos y casos aislados, sin leer datos de usuarios.
-- Esperado: RLS activo, una política SELECT, restricciones validadas,
-- ninguna escritura directa por los clientes y cinco casos con pasa=true.
BEGIN TRANSACTION READ ONLY;

WITH tabla AS (
    SELECT oid, relrowsecurity FROM pg_class
    WHERE oid = 'public.mission_lateness_strikes'::regclass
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
    FROM tabla AS t CROSS JOIN (VALUES ('anon'), ('authenticated')) AS roles(rol)
),
rutinas AS (
    SELECT p.oid::regprocedure AS firma, p.prosecdef AS security_definer, p.proconfig AS configuracion,
           pg_get_function_result(p.oid) AS devuelve,
           has_function_privilege('anon', p.oid, 'EXECUTE') AS ejecuta_anon,
           has_function_privilege('authenticated', p.oid, 'EXECUTE') AS ejecuta_authenticated
    FROM pg_proc AS p
    WHERE p.oid IN ('public.get_mission_strike_candidates(uuid)'::regprocedure,
                    'public.assign_mission_lateness_strike(uuid,uuid,text)'::regprocedure)
),
casos AS (
    SELECT *
    FROM (VALUES
        ('posterior al inicio', '2026-11-29 15:00:00-05'::timestamptz, '2026-11-29 15:00:01-05'::timestamptz, true),
        ('igual al inicio', '2026-11-29 15:00:00-05', '2026-11-29 15:00:00-05', false),
        ('anterior al inicio', '2026-11-29 15:00:00-05', '2026-11-29 14:59:59-05', false),
        ('marca ausente', '2026-11-29 15:00:00-05', NULL, false),
        ('inicio ausente', NULL, '2026-11-29 15:00:01-05', false)
    ) AS v(caso, inicio, llegada, esperado)
)
SELECT
    t.relrowsecurity AS rls_activo,
    (SELECT jsonb_agg(to_jsonb(k) ORDER BY k.nombre) FROM restricciones AS k) AS restricciones,
    (SELECT jsonb_agg(to_jsonb(p) ORDER BY p.rol) FROM permisos AS p) AS permisos,
    (SELECT jsonb_agg(to_jsonb(f) ORDER BY f.firma::text) FROM rutinas AS f) AS rutinas,
    (SELECT jsonb_agg(to_jsonb(p)) FROM pg_policies AS p
     WHERE p.schemaname = 'public' AND p.tablename = 'mission_lateness_strikes') AS politicas,
    (SELECT jsonb_agg(jsonb_build_object(
        'caso', c.caso, 'esperado', c.esperado,
        'pasa', coalesce(c.llegada > c.inicio, false) = c.esperado
    ) ORDER BY c.caso) FROM casos AS c) AS pruebas_temporales
FROM tabla AS t;

COMMIT;
-- Las relaciones, los permisos y los límites no reemplazan las pruebas
-- con sesiones reales de propietario, solucionador y publicador ajeno.
