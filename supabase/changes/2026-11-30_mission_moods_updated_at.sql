-- HU-061: hora en que cada solucionador cambió su estado de ánimo.
-- Requiere 2026-11-30_mission_moods.sql. Aplicar en coordinación con el Líder Técnico.
-- Idempotente: se puede ejecutar más de una vez.
ALTER TABLE public.mission_moods
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL;

-- La hora la fija siempre la base de datos, aunque el cliente envíe otra.
CREATE OR REPLACE FUNCTION public.touch_mission_mood()
RETURNS TRIGGER LANGUAGE plpgsql SET search_path = '' AS $function$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END
$function$;

DROP TRIGGER IF EXISTS mission_moods_touch ON public.mission_moods;
CREATE TRIGGER mission_moods_touch BEFORE INSERT OR UPDATE ON public.mission_moods
    FOR EACH ROW EXECUTE FUNCTION public.touch_mission_mood();

NOTIFY pgrst, 'reload schema';

-- Reversa (solo si es necesario):
-- DROP TRIGGER IF EXISTS mission_moods_touch ON public.mission_moods;
-- DROP FUNCTION IF EXISTS public.touch_mission_mood();
-- ALTER TABLE public.mission_moods DROP COLUMN IF EXISTS updated_at;
