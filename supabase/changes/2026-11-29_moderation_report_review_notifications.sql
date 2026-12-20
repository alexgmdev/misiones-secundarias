-- Cambio de estado y notificación al denunciante en una única transacción.
CREATE TABLE IF NOT EXISTS public.user_notifications (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    user_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE NOT NULL,
    title TEXT NOT NULL,
    message TEXT NOT NULL,
    source_report_id UUID REFERENCES public.moderation_reports(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL,
    read_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS user_notifications_user_created_idx
    ON public.user_notifications (user_id, created_at DESC);

ALTER TABLE public.user_notifications ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users read own notifications" ON public.user_notifications;
CREATE POLICY "Users read own notifications" ON public.user_notifications
    FOR SELECT TO authenticated USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users mark own notifications read" ON public.user_notifications;
CREATE POLICY "Users mark own notifications read" ON public.user_notifications
    FOR UPDATE TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

REVOKE ALL ON public.user_notifications FROM anon, authenticated;
GRANT SELECT ON public.user_notifications TO authenticated;
GRANT UPDATE (read_at) ON public.user_notifications TO authenticated;

CREATE OR REPLACE FUNCTION public.mark_moderation_report_in_review(p_report_id UUID)
RETURNS TEXT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_reporter_id UUID;
    v_role TEXT;
BEGIN
    SELECT role INTO v_role FROM public.profiles WHERE id = auth.uid();
    IF v_role IS DISTINCT FROM 'moderator' THEN
        RAISE EXCEPTION 'Solo un moderador puede actualizar reportes.' USING ERRCODE = '42501';
    END IF;

    UPDATE public.moderation_reports
       SET status = 'En revisión'
     WHERE id = p_report_id AND status = 'Pendiente'
     RETURNING reporter_id INTO v_reporter_id;
    IF v_reporter_id IS NULL THEN
        RAISE EXCEPTION 'El reporte no existe o ya no está pendiente.' USING ERRCODE = 'P0002';
    END IF;

    INSERT INTO public.user_notifications (user_id, title, message, source_report_id)
    VALUES (
        v_reporter_id,
        'Tu reporte está en revisión',
        'El equipo de moderación comenzó a investigar tu denuncia.',
        p_report_id
    );

    RETURN 'En revisión';
END;
$$;

REVOKE ALL ON FUNCTION public.mark_moderation_report_in_review(UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.mark_moderation_report_in_review(UUID) TO authenticated;

NOTIFY pgrst, 'reload schema';
