-- HU-130 | 02 Broadcast privado del panel del publicador.
-- Ejecutar después de revisar 01. Transaccional y repetible.
-- No agrega tablas a supabase_realtime ni cambia las políticas de negocio.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $check$
DECLARE
    missing_columns text[];
BEGIN
    IF to_regprocedure('realtime.send(jsonb,text,text,boolean)') IS NULL
       OR to_regprocedure('realtime.topic()') IS NULL
       OR to_regprocedure('public.is_active_account()') IS NULL
       OR NOT COALESCE((
        SELECT relrowsecurity FROM pg_class WHERE oid = to_regclass('realtime.messages')
    ), false)
    THEN
        RAISE EXCEPTION 'HU-130: falta el contrato de Broadcast, cuenta activa o RLS';
    END IF;

    IF NOT has_function_privilege(current_user, 'realtime.send(jsonb,text,text,boolean)', 'EXECUTE')
       OR NOT has_function_privilege('authenticated', 'realtime.topic()', 'EXECUTE')
       OR NOT has_function_privilege('authenticated', 'public.is_active_account()', 'EXECUTE')
    THEN
        RAISE EXCEPTION 'HU-130: faltan permisos sobre las funciones requeridas';
    END IF;

    SELECT array_agg(e.s || '.' || e.t || '.' || e.c ORDER BY e.s, e.t, e.c) INTO missing_columns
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
    );

    IF missing_columns IS NOT NULL OR NOT EXISTS (
        SELECT 1 FROM pg_constraint AS c
        JOIN pg_attribute AS src ON src.attrelid = c.conrelid AND c.conkey = ARRAY[src.attnum]
        JOIN pg_attribute AS dest ON dest.attrelid = c.confrelid AND c.confkey = ARRAY[dest.attnum]
        WHERE c.contype = 'f'
          AND c.conrelid = to_regclass('public.mission_surrender_votes')
          AND c.confrelid = to_regclass('public.mission_surrender_requests')
          AND src.attname = 'request_id' AND dest.attname = 'id'
          AND c.convalidated
    ) THEN
        RAISE EXCEPTION 'HU-130: verificar columnas (%), tipos y FK de votos', missing_columns;
    END IF;

    IF EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'realtime' AND tablename = 'messages'
          AND policyname <> 'hu130_read_own_live_panel'
    ) THEN
        RAISE EXCEPTION 'HU-130: revisar primero la compatibilidad de otras políticas de realtime.messages';
    END IF;
END;
$check$;

-- Solo el publicador activo de la misión puede leer su tema privado.
-- La parte final del tema es el publicador actual. Si cambia el dueño,
-- las emisiones nuevas cambian de tema incluso con conexiones antiguas.
DROP POLICY IF EXISTS hu130_read_own_live_panel ON realtime.messages;
CREATE POLICY hu130_read_own_live_panel ON realtime.messages
    FOR SELECT TO authenticated
    USING (
        extension = 'broadcast'
        AND topic = (SELECT realtime.topic())
        AND (SELECT public.is_active_account())
        AND EXISTS (
            SELECT 1 FROM public.missions AS m
            WHERE m.publisher_id = (SELECT auth.uid())
              AND 'hu130:mission:' || m.id::text || ':' || m.publisher_id::text = realtime.messages.topic
        )
    );

CREATE OR REPLACE FUNCTION public.hu130_broadcast_live_panel_change()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    previous_mission uuid;
    next_mission uuid;
BEGIN
    IF TG_OP = 'UPDATE' THEN
        IF OLD IS NOT DISTINCT FROM NEW THEN
            RETURN NULL;
        END IF;
    END IF;

    -- Los votos se relacionan con la misión a través de la solicitud.
    -- En un borrado en cascada, el trigger de la solicitud ya avisa.
    IF TG_TABLE_NAME = 'mission_surrender_votes' THEN
        IF TG_OP IN ('UPDATE', 'DELETE') THEN
            SELECT r.mission_id INTO previous_mission
            FROM public.mission_surrender_requests AS r WHERE r.id = OLD.request_id;
        END IF;
        IF TG_OP IN ('INSERT', 'UPDATE') THEN
            SELECT r.mission_id INTO next_mission
            FROM public.mission_surrender_requests AS r WHERE r.id = NEW.request_id;
        END IF;
    ELSE
        IF TG_OP IN ('UPDATE', 'DELETE') THEN
            previous_mission := OLD.mission_id;
        END IF;
        IF TG_OP IN ('INSERT', 'UPDATE') THEN
            next_mission := NEW.mission_id;
        END IF;
    END IF;

    -- El aviso no contiene filas, votos, datos personales ni estados de ánimo.
    -- Deja de enviar a publicadores suspendidos o desactivados aunque ya
    -- tengan una suscripción autorizada en la caché del servicio Realtime.
    PERFORM realtime.send(
        '{}'::jsonb,
        'panel_changed',
        'hu130:mission:' || m.id::text || ':' || m.publisher_id::text,
        true
    )
    FROM public.missions AS m
    WHERE m.id IN (previous_mission, next_mission)
      AND NOT EXISTS (SELECT 1 FROM public.account_suspensions AS s WHERE s.user_id = m.publisher_id)
      AND NOT EXISTS (SELECT 1 FROM public.account_deactivations AS d WHERE d.user_id = m.publisher_id);

    RETURN NULL;
EXCEPTION
    WHEN OTHERS THEN
        -- Una emisión fallida no debe cancelar una postulación, voto u otra escritura.
        -- La app seguirá reconciliando el estado por sus consultas habituales.
        RAISE WARNING 'HU-130: no se pudo emitir panel_changed (SQLSTATE %)', SQLSTATE;
        RETURN NULL;
END;
$function$;

REVOKE ALL ON FUNCTION public.hu130_broadcast_live_panel_change() FROM PUBLIC, anon, authenticated;

DO $triggers$
DECLARE
    relation_name text;
BEGIN
    FOREACH relation_name IN ARRAY ARRAY['applications', 'mission_checklist_items', 'mission_moods', 'mission_pauses', 'mission_progress_signals', 'mission_surrender_requests', 'mission_surrender_votes']
    LOOP
        EXECUTE format(
            'CREATE OR REPLACE TRIGGER hu130_broadcast_live_panel
             AFTER INSERT OR UPDATE OR DELETE ON public.%I
             FOR EACH ROW EXECUTE FUNCTION public.hu130_broadcast_live_panel_change()',
            relation_name
        );
    END LOOP;
END;
$triggers$;

COMMIT;
