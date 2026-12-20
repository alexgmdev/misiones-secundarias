-- HU-072 | Verificación posterior de solo lectura. Devuelve una fila.
-- Esperado: RLS activo, PK/FK/CHECK validados, trigger activo, acceso directo
-- denegado y RPC de resumen ejecutable solo por authenticated entre los clientes.
-- Los casos de fechas son datos aislados de prueba. No se guardan en misiones.
BEGIN TRANSACTION READ ONLY;

WITH tabla AS (
    SELECT oid, relrowsecurity AS rls_activo
    FROM pg_class
    WHERE oid = 'public.mission_lifecycle_times'::regclass
),
restricciones AS (
    SELECT k.conname AS nombre, k.convalidated AS validada,
           pg_get_constraintdef(k.oid) AS definicion
    FROM pg_constraint AS k JOIN tabla AS t ON t.oid = k.conrelid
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
    SELECT p.oid::regprocedure AS firma,
           pg_get_function_result(p.oid) AS devuelve,
           pg_get_userbyid(p.proowner) AS propietario,
           p.prosecdef AS security_definer,
           p.proconfig AS configuracion,
           has_function_privilege('anon', p.oid, 'EXECUTE') AS ejecuta_anon,
           has_function_privilege('authenticated', p.oid, 'EXECUTE') AS ejecuta_authenticated
    FROM pg_proc AS p
    WHERE p.oid IN ('public.record_mission_lifecycle_times()'::regprocedure,
                    'public.get_post_mission_summary(uuid)'::regprocedure)
),
casos AS (
    SELECT *
    FROM (VALUES
        ('dos horas y quince minutos', '2026-11-29 09:00-05'::timestamptz, '2026-11-29 11:15-05'::timestamptz, 8100::bigint),
        ('treinta y siete minutos', '2026-11-29 09:00-05', '2026-11-29 09:37-05', 2220),
        ('cruce de día', '2026-11-29 23:45-05', '2026-11-30 00:15-05', 1800),
        ('más de un día', '2026-11-29 09:00-05', '2026-11-30 11:15-05', 94500),
        ('sin inicio', NULL, '2026-11-29 11:15-05', NULL),
        ('sin cierre', '2026-11-29 09:00-05', NULL, NULL),
        ('sin marcas', NULL, NULL, NULL),
        ('orden inválido', '2026-11-29 11:15-05', '2026-11-29 09:00-05', NULL)
    ) AS v(caso, inicio, cierre, esperado)
),
calculo AS (
    SELECT caso, esperado,
           CASE WHEN cierre >= inicio
                THEN floor(extract(epoch FROM cierre - inicio))::bigint
           END AS obtenido
    FROM casos
)
SELECT
    t.rls_activo,
    (SELECT jsonb_agg(to_jsonb(k) ORDER BY k.nombre) FROM restricciones AS k) AS restricciones,
    (SELECT jsonb_agg(to_jsonb(p) ORDER BY p.rol) FROM permisos AS p) AS permisos_directos,
    (SELECT jsonb_agg(to_jsonb(f) ORDER BY f.firma::text) FROM rutinas AS f) AS rutinas,
    (
        SELECT jsonb_build_object('estado', g.tgenabled, 'definicion', pg_get_triggerdef(g.oid))
        FROM pg_trigger AS g
        WHERE g.tgrelid = 'public.missions'::regclass
          AND g.tgname = 'hu072_record_mission_lifecycle_times'
          AND NOT g.tgisinternal
    ) AS trigger,
    (SELECT count(*) FROM pg_policies
     WHERE schemaname = 'public' AND tablename = 'mission_lifecycle_times') AS politicas_directas,
    (SELECT jsonb_agg(to_jsonb(c) || jsonb_build_object('pasa', c.obtenido IS NOT DISTINCT FROM c.esperado)
                      ORDER BY c.caso)
     FROM calculo AS c) AS pruebas_calculo
FROM tabla AS t;

COMMIT;
-- Verificar aparte con misiones y sesiones de prueba: transición real,
-- reintentos, consulta acreditada y denegación para un usuario no acreditado.
