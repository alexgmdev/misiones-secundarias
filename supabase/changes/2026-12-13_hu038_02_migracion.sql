-- HU-038 · 02 · Migración
-- Regla de negocio: "Si la misión tiene participantes aceptados, la cancelación
-- abre votación/notificación en el foro. Si no tiene participantes, se cancela
-- directamente."
--
-- Implementación: la cancelación la sigue haciendo la app con un UPDATE normal
-- (ya permitido por RLS + GRANT UPDATE(status)). Este trigger detecta esa
-- cancelación hecha por el propio publicador y:
--   1. Notifica a los postulantes activos (Postulado / Aceptado).
--   2. Si hay al menos un participante aceptado, publica un aviso en el foro.
--
-- No modifica ni borra datos existentes: solo aplica a cancelaciones futuras.
-- Es idempotente (se puede ejecutar varias veces sin duplicar el trigger).

CREATE OR REPLACE FUNCTION public.notify_mission_cancelled_by_publisher()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $hu038$
DECLARE
    v_accepted INTEGER;
    v_pending  INTEGER;
BEGIN
    -- Solo nos interesa la transición a 'Cancelada' desde un estado cancelable.
    IF NEW.status <> 'Cancelada' OR OLD.status NOT IN ('Publicada', 'Asignada') THEN
        RETURN NULL;
    END IF;

    -- Solo cuando la cancelación la ejecuta el propio publicador (app).
    -- Las suspensiones de moderación y las rendiciones votadas no se ven afectadas
    -- porque no las ejecuta el publisher ni usan estos estados de origen.
    IF auth.uid() IS NULL OR auth.uid() <> NEW.publisher_id THEN
        RETURN NULL;
    END IF;

    SELECT count(*) FILTER (WHERE a.status = 'Aceptado'),
           count(*) FILTER (WHERE a.status = 'Postulado')
      INTO v_accepted, v_pending
      FROM public.applications a
     WHERE a.mission_id = NEW.id;

    -- Sin postulantes activos: cancelación directa, no hay a quién avisar.
    IF coalesce(v_accepted, 0) + coalesce(v_pending, 0) = 0 THEN
        RETURN NULL;
    END IF;

    INSERT INTO public.user_notifications (user_id, title, message)
    SELECT a.solver_id,
           'Misión cancelada',
           'La misión «' || NEW.title || '» fue cancelada por el publicador. ' ||
           'La actividad queda liberada y ya no se realizará.'
      FROM public.applications a
     WHERE a.mission_id = NEW.id
       AND a.status IN ('Postulado', 'Aceptado');

    -- Con participantes aceptados, además se deja constancia en el foro.
    IF coalesce(v_accepted, 0) > 0 THEN
        INSERT INTO public.mission_forum_questions (mission_id, author_id, title, content)
        VALUES (
            NEW.id,
            NEW.publisher_id,
            'Misión cancelada',
            'La misión «' || NEW.title || '» fue cancelada por el publicador. ' ||
            'La actividad queda liberada y no se realizará. Este aviso queda en el foro ' ||
            'para que los participantes lo consulten.'
        );
    END IF;

    RETURN NULL;
END;
$hu038$;

-- Es una función de trigger: nadie debe invocarla por RPC.
REVOKE ALL ON FUNCTION public.notify_mission_cancelled_by_publisher() FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS missions_cancel_notify ON public.missions;
CREATE TRIGGER missions_cancel_notify
AFTER UPDATE OF status ON public.missions
FOR EACH ROW
EXECUTE FUNCTION public.notify_mission_cancelled_by_publisher();
