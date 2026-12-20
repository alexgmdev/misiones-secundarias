-- Suspensión definitiva de misiones reportadas: razón auditable, baja pública,
-- cancelación de postulaciones activas y avisos transaccionales.

-- La migración también puede aplicarse en instalaciones donde aún no se haya
-- desplegado el ocultamiento preventivo.
ALTER TABLE public.missions
    ADD COLUMN IF NOT EXISTS moderation_hidden BOOLEAN DEFAULT false NOT NULL;

ALTER TABLE public.applications
    DROP CONSTRAINT IF EXISTS applications_status_check;
ALTER TABLE public.applications
    ADD CONSTRAINT applications_status_check
    CHECK (status IN ('Postulado', 'Aceptado', 'Rechazado', 'Cancelada por moderación'));

CREATE TABLE IF NOT EXISTS public.moderation_audit_log (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    moderator_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    report_id UUID REFERENCES public.moderation_reports(id) ON DELETE SET NULL,
    mission_id UUID REFERENCES public.missions(id) ON DELETE SET NULL,
    action TEXT NOT NULL,
    reason TEXT NOT NULL CONSTRAINT moderation_audit_reason_length CHECK (char_length(btrim(reason)) BETWEEN 1 AND 500),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);
CREATE INDEX IF NOT EXISTS moderation_audit_log_mission_created_idx
    ON public.moderation_audit_log (mission_id, created_at DESC);

ALTER TABLE public.moderation_audit_log ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Moderators read moderation audit log" ON public.moderation_audit_log;
CREATE POLICY "Moderators read moderation audit log" ON public.moderation_audit_log
    FOR SELECT TO authenticated
    USING (EXISTS (SELECT 1 FROM public.profiles WHERE id = auth.uid() AND role = 'moderator'));
REVOKE ALL ON public.moderation_audit_log FROM anon, authenticated;
GRANT SELECT ON public.moderation_audit_log TO authenticated;

DROP POLICY IF EXISTS "Published missions viewable" ON public.missions;
CREATE POLICY "Published missions viewable" ON public.missions FOR SELECT
    USING (
        status NOT IN ('Borrador', 'Suspendida')
        AND (NOT moderation_hidden OR auth.uid() = publisher_id)
    );
DROP POLICY IF EXISTS "Applicants can view their suspended missions" ON public.missions;
CREATE POLICY "Applicants can view their suspended missions" ON public.missions FOR SELECT TO authenticated
    USING (
        status = 'Suspendida'
        AND EXISTS (
            SELECT 1 FROM public.applications a
             WHERE a.mission_id = missions.id AND a.solver_id = auth.uid()
        )
    );

-- La consulta de catálogo nunca entrega misiones suspendidas, incluso si un
-- usuario estuvo postulado; el acceso al historial se limita al JOIN propio.
CREATE OR REPLACE VIEW public.public_missions
    WITH (security_invoker = true) AS
SELECT id,
       publisher_id,
       title,
       description,
       category,
       requirements,
       meeting_point,
       modality,
       date_time,
       max_participants,
       status,
       created_at,
       ST_AsText(ST_SnapToGrid(location::geometry, 0.01)) AS location,
       reward,
       moderation_hidden
FROM public.missions
WHERE status <> 'Suspendida';
GRANT SELECT ON public.public_missions TO anon, authenticated;

CREATE OR REPLACE FUNCTION public.suspend_reported_mission(p_report_id UUID, p_reason TEXT)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_role TEXT;
    v_target_id TEXT;
    v_report_status TEXT;
    v_mission_id UUID;
    v_publisher_id UUID;
    v_title TEXT;
    v_reporter_id UUID;
    v_reason TEXT := btrim(coalesce(p_reason, ''));
BEGIN
    SELECT role INTO v_role FROM public.profiles WHERE id = auth.uid();
    IF v_role IS DISTINCT FROM 'moderator' THEN
        RAISE EXCEPTION 'Solo un moderador puede suspender misiones reportadas.' USING ERRCODE = '42501';
    END IF;
    IF char_length(v_reason) NOT BETWEEN 1 AND 500 THEN
        RAISE EXCEPTION 'El motivo debe contener entre 1 y 500 caracteres.' USING ERRCODE = '22023';
    END IF;

    SELECT target_id, status, reporter_id INTO v_target_id, v_report_status, v_reporter_id
      FROM public.moderation_reports
     WHERE id = p_report_id AND target_type = 'Misión';
    IF NOT FOUND THEN
        RAISE EXCEPTION 'No se encontró un reporte de misión válido.' USING ERRCODE = 'P0002';
    END IF;
    IF v_report_status NOT IN ('Pendiente', 'En revisión') THEN
        RAISE EXCEPTION 'Solo se pueden suspender misiones con reportes activos.' USING ERRCODE = '22023';
    END IF;
    IF v_target_id !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' THEN
        RAISE EXCEPTION 'El reporte no contiene un identificador de misión válido.' USING ERRCODE = '22023';
    END IF;

    v_mission_id := v_target_id::UUID;
    UPDATE public.missions
       SET status = 'Suspendida', moderation_hidden = true
     WHERE id = v_mission_id AND status NOT IN ('Suspendida', 'Completada', 'Cancelada')
     RETURNING publisher_id, title INTO v_publisher_id, v_title;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'La misión no existe, ya está suspendida o ya fue completada/cancelada.' USING ERRCODE = 'P0002';
    END IF;

    INSERT INTO public.moderation_audit_log (moderator_id, report_id, mission_id, action, reason)
    VALUES (auth.uid(), p_report_id, v_mission_id, 'Misión suspendida', v_reason);

    INSERT INTO public.user_notifications (user_id, title, message, source_report_id)
    SELECT recipients.user_id,
           'Misión suspendida por moderación',
           'La misión «' || v_title || '» fue suspendida. Las postulaciones activas se cancelaron. Motivo: ' || v_reason,
           p_report_id
      FROM (
          SELECT v_publisher_id AS user_id
          UNION
          SELECT v_reporter_id AS user_id
          UNION
          SELECT solver_id FROM public.applications
           WHERE mission_id = v_mission_id AND status IN ('Postulado', 'Aceptado')
      ) AS recipients
     WHERE recipients.user_id IS NOT NULL;

    UPDATE public.applications
       SET status = 'Cancelada por moderación'
     WHERE mission_id = v_mission_id AND status IN ('Postulado', 'Aceptado');

    RETURN TRUE;
END;
$$;

REVOKE ALL ON FUNCTION public.suspend_reported_mission(UUID, TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.suspend_reported_mission(UUID, TEXT) TO authenticated;
