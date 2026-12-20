-- HU-130 | 04 Reversión. Elimina únicamente los objetos de esta HU.
-- No modifica datos de negocio. Los avisos ya escritos siguen la retención
-- normal de Supabase Realtime. Android debe conservar el refresco de respaldo.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $triggers$
DECLARE
    relation_name text;
BEGIN
    FOREACH relation_name IN ARRAY ARRAY['applications', 'mission_checklist_items', 'mission_moods', 'mission_pauses', 'mission_progress_signals', 'mission_surrender_requests', 'mission_surrender_votes']
    LOOP
        IF to_regclass(format('public.%I', relation_name)) IS NOT NULL THEN
            EXECUTE format('DROP TRIGGER IF EXISTS hu130_broadcast_live_panel ON public.%I', relation_name);
        END IF;
    END LOOP;
END;
$triggers$;

DROP FUNCTION IF EXISTS public.hu130_broadcast_live_panel_change();
DROP POLICY IF EXISTS hu130_read_own_live_panel ON realtime.messages;

COMMIT;
