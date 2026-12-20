-- HU-038 · 04 · Rollback
-- Revierte únicamente la automatización de avisos.
-- Las notificaciones y avisos de foro ya generados NO se borran
-- (son datos legítimos del usuario y su eliminación podría perder información).

DROP TRIGGER IF EXISTS missions_cancel_notify ON public.missions;
DROP FUNCTION IF EXISTS public.notify_mission_cancelled_by_publisher();

-- Fin del rollback.
