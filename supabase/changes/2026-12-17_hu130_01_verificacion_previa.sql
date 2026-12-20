-- HU-130 | 01 Verificación previa. Solo consulta metadatos.
-- Continuar si el contrato existe, no faltan columnas y la FK esperada está validada.
-- Revisar cualquier política ajena: una política permisiva amplia puede autorizar
-- la suscripción a otros temas. No reemplazar políticas de otras historias.
BEGIN TRANSACTION READ ONLY;

SELECT
    to_regprocedure('realtime.send(jsonb,text,text,boolean)') AS emision,
    to_regprocedure('realtime.topic()') AS consulta_tema,
    to_regprocedure('public.is_active_account()') AS consulta_cuenta_activa,
    COALESCE((
        SELECT relrowsecurity FROM pg_class WHERE oid = to_regclass('realtime.messages')
    ), false) AS rls_messages_activo,
    has_function_privilege(current_user, to_regprocedure('realtime.send(jsonb,text,text,boolean)'), 'EXECUTE')
        AS editor_puede_emitir,
    has_function_privilege('authenticated', to_regprocedure('realtime.topic()'), 'EXECUTE')
        AS authenticated_puede_consultar_tema,
    has_function_privilege('authenticated', to_regprocedure('public.is_active_account()'), 'EXECUTE')
        AS authenticated_puede_consultar_cuenta,
    EXISTS (
        SELECT 1 FROM pg_constraint AS c
        JOIN pg_attribute AS src ON src.attrelid = c.conrelid AND c.conkey = ARRAY[src.attnum]
        JOIN pg_attribute AS dest ON dest.attrelid = c.confrelid AND c.confkey = ARRAY[dest.attnum]
        WHERE c.contype = 'f'
          AND c.conrelid = to_regclass('public.mission_surrender_votes')
          AND c.confrelid = to_regclass('public.mission_surrender_requests')
          AND src.attname = 'request_id' AND dest.attname = 'id'
          AND c.convalidated
    ) AS fk_voto_solicitud_validada,
    COALESCE((SELECT array_agg(e.s || '.' || e.t || '.' || e.c ORDER BY e.s, e.t, e.c)
    FROM (VALUES
        ('public', 'applications', 'mission_id', 'uuid'),
        ('public', 'mission_checklist_items', 'mission_id', 'uuid'),
        ('public', 'mission_moods', 'mission_id', 'uuid'),
        ('public', 'mission_pauses', 'mission_id', 'uuid'),
        ('public', 'mission_progress_signals', 'mission_id', 'uuid'),
        ('public', 'mission_surrender_requests', 'mission_id', 'uuid'),
        ('public', 'mission_surrender_votes', 'request_id', 'uuid'),
        ('public', 'mission_surrender_requests', 'id', 'uuid'),
        ('public', 'missions', 'id', 'uuid'),
        ('public', 'missions', 'publisher_id', 'uuid'),
        ('public', 'account_suspensions', 'user_id', 'uuid'),
        ('public', 'account_deactivations', 'user_id', 'uuid'),
        ('realtime', 'messages', 'topic', 'text'),
        ('realtime', 'messages', 'extension', '*')
    ) AS e(s, t, c, expected_type)
    WHERE NOT EXISTS (
        SELECT 1 FROM information_schema.columns AS c
        WHERE c.table_schema = e.s AND c.table_name = e.t AND c.column_name = e.c
          AND (e.expected_type = '*' OR c.udt_name = e.expected_type)
    )), ARRAY[]::text[]) AS columnas_faltantes_o_incompatibles,
    COALESCE((
        SELECT jsonb_agg(to_jsonb(p) ORDER BY p.policyname)
        FROM pg_policies AS p
        WHERE p.schemaname = 'realtime' AND p.tablename = 'messages'
          AND p.policyname <> 'hu130_read_own_live_panel'
    ), '[]'::jsonb) AS otras_politicas_messages;

COMMIT;
