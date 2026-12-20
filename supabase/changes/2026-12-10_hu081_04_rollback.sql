-- HU-081 | Reversión manual y condicionada. Solo con aprobación del equipo.
-- Elimina el catálogo, el registro de XP, las columnas de perfil y las funciones. La XP acumulada se
-- pierde: conservarla antes si hace falta. Las notificaciones ya entregadas se conservan.
-- Desactivación parcial (detiene el otorgamiento y conserva XP y marcos), solo esto:
--   DROP TRIGGER hu081_award_xp_on_verification ON public.mission_participation_verifications;
-- Antes de revertir, desplegar una versión de la app que no use las RPC (o aceptar que mostrará Nivel 1).
BEGIN;
SET LOCAL lock_timeout = '5s';

DROP TRIGGER IF EXISTS hu081_award_xp_on_verification ON public.mission_participation_verifications;

-- Sin CASCADE: si hay consumidores nuevos, PostgreSQL detiene la reversión.
DROP FUNCTION IF EXISTS public.get_my_progress();
DROP FUNCTION IF EXISTS public.mark_xp_seen(int);
DROP FUNCTION IF EXISTS public.equip_frame(text);
DROP FUNCTION IF EXISTS public.unequip_frame();
DROP FUNCTION IF EXISTS public.hu081_award_xp_on_verification();
DROP FUNCTION IF EXISTS public.award_mission_xp(uuid, boolean);
DROP FUNCTION IF EXISTS public.level_for_xp(int);
DROP FUNCTION IF EXISTS public.xp_for_mission(text, bigint);

-- La FK de equipped_frame se elimina con la columna, antes que el catálogo.
ALTER TABLE public.profiles DROP COLUMN IF EXISTS equipped_frame;
ALTER TABLE public.profiles DROP COLUMN IF EXISTS xp_total;
DROP TABLE IF EXISTS public.xp_events;
DROP TABLE IF EXISTS public.collectible_frames;

-- Restaura el comentario original de HU-042/043. Si el 01 anotó otro valor, ajustarlo aquí.
COMMENT ON COLUMN public.profiles.level IS 'Nivel del usuario en la plataforma.';

NOTIFY pgrst, 'reload schema';

COMMIT;
