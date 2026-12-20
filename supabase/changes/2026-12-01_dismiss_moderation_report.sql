-- Función RPC para desestimar un reporte infundado (HU - Moderación y Seguridad)
CREATE OR REPLACE FUNCTION public.dismiss_moderation_report(p_report_id UUID)
RETURNS TEXT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_report RECORD;
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM public.profiles WHERE id = auth.uid() AND role = 'moderator'
    ) THEN
        RAISE EXCEPTION 'Acceso denegado: Se requiere rol de moderador.';
    END IF;

    SELECT * INTO v_report
    FROM public.moderation_reports
    WHERE id = p_report_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'No se encontró el reporte especificado.';
    END IF;

    IF v_report.status NOT IN ('Pendiente', 'En revisión') THEN
        RAISE EXCEPTION 'Solo se pueden desestimar reportes activos.';
    END IF;

    UPDATE public.moderation_reports
    SET status = 'Desestimado'
    WHERE id = p_report_id;

    -- Notificar al denunciante sobre la resolución del reporte
    INSERT INTO public.user_notifications (user_id, source_report_id, title, message)
    VALUES (
        v_report.reporter_id,
        p_report_id,
        'Reporte desestimado',
        'El equipo de moderación revisó tu reporte y determinó que el contenido cumple con las normas comunitarias.'
    );

    RETURN 'Desestimado';
END;
$$;

COMMENT ON FUNCTION public.dismiss_moderation_report(UUID) IS 'Archiva un reporte infundado como Desestimado sin aplicar sanciones.';
GRANT EXECUTE ON FUNCTION public.dismiss_moderation_report(UUID) TO authenticated;
