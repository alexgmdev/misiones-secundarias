-- HU-031 | 03 Verificación posterior. Solo metadatos y conteos.
-- Esperado: índices de integridad en cero, RLS activo, tres triggers activos
-- y ausencia de permisos directos de cliente sobre los datos privados.
-- No devuelve direcciones, coordenadas ni identificadores de las misiones.
BEGIN TRANSACTION READ ONLY;

WITH snapshot AS (
    SELECT
        count(*) FILTER (WHERE d.mission_id IS NULL) AS misiones_sin_registro_privado,
        count(*) FILTER (WHERE m.meeting_point IS NOT NULL) AS direcciones_en_tabla_publica,
        count(*) FILTER (
            WHERE d.mission_id IS NOT NULL
              AND extensions.st_asewkb(m.location::extensions.geometry)
                  IS DISTINCT FROM extensions.st_asewkb(
                      extensions.st_snaptogrid(d.location::extensions.geometry, 0.01)
                  )
        ) AS proyecciones_incorrectas
    FROM public.missions AS m
    LEFT JOIN public.mission_exact_locations AS d ON d.mission_id = m.id
), acceso AS (
    SELECT roles.rol,
           has_any_column_privilege(roles.rol, 'public.mission_exact_locations', 'SELECT') AS lectura_directa,
           has_any_column_privilege(roles.rol, 'public.mission_exact_locations', 'INSERT') AS insercion_directa,
           has_any_column_privilege(roles.rol, 'public.mission_exact_locations', 'UPDATE') AS actualizacion_directa,
           has_table_privilege(roles.rol, 'public.mission_exact_locations', 'DELETE') AS borrado_directo,
           has_table_privilege(roles.rol, 'public.mission_exact_locations', 'TRUNCATE') AS truncado_directo,
           has_table_privilege(roles.rol, 'public.mission_exact_locations', 'TRIGGER') AS crea_trigger
    FROM (VALUES ('anon'), ('authenticated')) AS roles(rol)
), triggers AS (
    SELECT t.tgname AS nombre, t.tgenabled IN ('O', 'A') AS activo,
           t.tgfoid = 'public.hu031_project_location_change()'::regprocedure AS vinculado,
           pg_get_triggerdef(t.oid) AS definicion
    FROM pg_trigger AS t
    WHERE t.tgrelid = 'public.missions'::regclass
      AND t.tgname IN ('hu031_capture_insert', 'hu031_capture_location', 'hu031_capture_meeting_point')
      AND NOT t.tgisinternal
), rutinas AS (
    SELECT p.oid::regprocedure::text AS firma, p.prosecdef AS security_definer, p.proconfig AS configuracion,
           has_function_privilege('anon', p.oid, 'EXECUTE') AS ejecuta_anon,
           has_function_privilege('authenticated', p.oid, 'EXECUTE') AS ejecuta_authenticated
    FROM pg_proc AS p
    WHERE p.oid IN (
        'public.get_mission_exact_location(uuid)'::regprocedure,
        'public.hu031_owner_draft_location(uuid)'::regprocedure,
        'public.hu031_project_location_change()'::regprocedure
    )
)
SELECT to_jsonb(snapshot) AS integridad,
       (SELECT relrowsecurity FROM pg_class WHERE oid = 'public.mission_exact_locations'::regclass) AS rls_activo,
       (SELECT reloptions FROM pg_class WHERE oid = 'public.public_missions'::regclass) AS opciones_vista_publica,
       (SELECT jsonb_agg(to_jsonb(a) ORDER BY a.rol) FROM acceso AS a) AS permisos_privados,
       COALESCE((SELECT jsonb_agg(to_jsonb(t) ORDER BY t.nombre) FROM triggers AS t), '[]'::jsonb) AS triggers,
       COALESCE((SELECT jsonb_agg(to_jsonb(f) ORDER BY f.firma) FROM rutinas AS f), '[]'::jsonb) AS rutinas,
       EXISTS (
           SELECT 1 FROM pg_publication_tables
           WHERE pubname = 'supabase_realtime' AND schemaname = 'public'
             AND tablename IN ('missions', 'mission_exact_locations')
       ) AS publicacion_realtime_sensible
FROM snapshot;

COMMIT;

-- Complementar con cuentas de prueba: anon, pendiente, rechazado, aceptado
-- de la misión, aceptado de otra misión y publicador del borrador.
-- Verificar también una edición de dirección/ubicación y una transición a remota.
