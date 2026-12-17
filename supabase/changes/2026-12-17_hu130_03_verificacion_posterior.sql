-- HU-130 | 03 Verificación posterior. Solo consulta metadatos.
-- Esperado: una función SECURITY DEFINER con search_path vacío, sin EXECUTE
-- para anon ni authenticated; siete triggers vinculados y activos; exactamente
-- la política SELECT del publicador activo; cero tablas de negocio publicadas.
-- Devuelve una sola fila para facilitar la revisión en el editor SQL.
BEGIN TRANSACTION READ ONLY;

WITH rutina AS (
    SELECT p.oid::regprocedure::text AS funcion,
           pg_get_userbyid(p.proowner) AS propietario,
           p.prosecdef AS security_definer,
           p.proconfig AS configuracion,
           has_function_privilege('anon', p.oid, 'EXECUTE') AS ejecuta_anon,
           has_function_privilege('authenticated', p.oid, 'EXECUTE') AS ejecuta_authenticated
    FROM pg_proc AS p
    WHERE p.oid = to_regprocedure('public.hu130_broadcast_live_panel_change()')
), triggers AS (
    SELECT expected.tabla,
           COALESCE(t.tgfoid = to_regprocedure('public.hu130_broadcast_live_panel_change()'), false) AS vinculado,
           COALESCE(t.tgenabled IN ('O', 'A'), false) AS habilitado,
           COALESCE(t.tgtype = 29, false) AS eventos_correctos
    FROM unnest(ARRAY['applications', 'mission_checklist_items', 'mission_moods', 'mission_pauses', 'mission_progress_signals', 'mission_surrender_requests', 'mission_surrender_votes']) AS expected(tabla)
    LEFT JOIN pg_trigger AS t
           ON t.tgrelid = to_regclass(format('public.%I', expected.tabla))
          AND t.tgname = 'hu130_broadcast_live_panel' AND NOT t.tgisinternal
), politicas AS (
    SELECT policyname, roles, cmd, qual, with_check
    FROM pg_policies
    WHERE schemaname = 'realtime' AND tablename = 'messages'
), publicadas AS (
    SELECT tablename
    FROM pg_publication_tables
    WHERE pubname = 'supabase_realtime' AND schemaname = 'public'
      AND tablename = ANY (ARRAY['applications', 'mission_checklist_items', 'mission_moods', 'mission_pauses', 'mission_progress_signals', 'mission_surrender_requests', 'mission_surrender_votes', 'missions'])
)
SELECT
    (SELECT to_jsonb(r) FROM rutina AS r) AS rutina,
    (SELECT jsonb_agg(to_jsonb(t) ORDER BY t.tabla) FROM triggers AS t) AS triggers,
    COALESCE((SELECT jsonb_agg(to_jsonb(p) ORDER BY p.policyname) FROM politicas AS p), '[]'::jsonb) AS politicas,
    COALESCE((SELECT jsonb_agg(p.tablename ORDER BY p.tablename) FROM publicadas AS p), '[]'::jsonb) AS tablas_publicadas;

COMMIT;

-- La conexión, el heartbeat y el aislamiento entre sesiones se comprueban
-- después de integrar Android. El editor no abre una sesión WebSocket.
