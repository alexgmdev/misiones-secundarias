-- Suspensión de cuenta por moderación con acceso limitado al flujo de apelación.

CREATE TABLE IF NOT EXISTS public.account_suspensions (
    user_id UUID PRIMARY KEY REFERENCES public.profiles(id) ON DELETE CASCADE,
    source_report_id UUID REFERENCES public.moderation_reports(id) ON DELETE SET NULL,
    suspended_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT timezone('utc'::text, now())
);
ALTER TABLE public.account_suspensions ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.account_suspensions FROM anon, authenticated;

CREATE TABLE IF NOT EXISTS public.user_appeals (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    user_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE NOT NULL,
    reason TEXT NOT NULL CONSTRAINT user_appeals_reason_length CHECK (char_length(btrim(reason)) BETWEEN 10 AND 2000),
    status TEXT NOT NULL DEFAULT 'Pendiente' CHECK (status IN ('Pendiente', 'En revisión', 'Aceptada', 'Rechazada')),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    reviewer_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    response TEXT
);
CREATE INDEX IF NOT EXISTS user_appeals_user_created_idx ON public.user_appeals (user_id, created_at DESC);
ALTER TABLE public.user_appeals ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Moderators read user appeals" ON public.user_appeals;
CREATE POLICY "Moderators read user appeals" ON public.user_appeals FOR SELECT TO authenticated
    USING (EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = auth.uid() AND p.role = 'moderator'));
REVOKE ALL ON public.user_appeals FROM anon, authenticated;
GRANT SELECT ON public.user_appeals TO authenticated;

-- Consultado por RLS en cada operación protegida: bloquea inmediatamente
-- sesiones que ya tenían un JWT antes de que la cuenta fuera suspendida.
CREATE OR REPLACE FUNCTION public.is_active_account()
RETURNS BOOLEAN
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.profiles p
         WHERE p.id = auth.uid()
           AND NOT EXISTS (SELECT 1 FROM public.account_suspensions s WHERE s.user_id = p.id)
    );
$$;
REVOKE ALL ON FUNCTION public.is_active_account() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.is_active_account() TO authenticated;

CREATE OR REPLACE FUNCTION public.get_my_account_status()
RETURNS TEXT
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
    SELECT CASE WHEN EXISTS (
        SELECT 1 FROM public.account_suspensions WHERE user_id = auth.uid()
    ) THEN 'Suspendida' ELSE 'Activa' END;
$$;
REVOKE ALL ON FUNCTION public.get_my_account_status() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_my_account_status() TO authenticated;

-- Restricción global mediante políticas restrictivas; las políticas
-- permisivas existentes se mantienen para cuentas activas.
DO $$
DECLARE
    v_table TEXT;
BEGIN
    FOREACH v_table IN ARRAY ARRAY[
        'profiles', 'profile_private', 'missions', 'applications',
        'mission_checklist_items', 'mission_pauses', 'mission_logbooks',
        'publisher_ratings', 'moderation_reports', 'moderation_sanctions',
        'user_notifications', 'moderation_audit_log'
    ] LOOP
        IF to_regclass('public.' || v_table) IS NOT NULL THEN
            EXECUTE format('DROP POLICY IF EXISTS %I ON public.%I', 'active_account_required_' || v_table, v_table);
            EXECUTE format(
                'CREATE POLICY %I ON public.%I AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_active_account()) WITH CHECK (public.is_active_account())',
                'active_account_required_' || v_table,
                v_table
            );
        END IF;
    END LOOP;
END;
$$;

-- Se restringen también las operaciones autenticadas de Storage. La lectura
-- pública anónima de avatares sigue siendo pública por diseño del bucket.
DROP POLICY IF EXISTS "active_account_required_storage" ON storage.objects;
CREATE POLICY "active_account_required_storage" ON storage.objects
    AS RESTRICTIVE FOR ALL TO authenticated
    USING (public.is_active_account())
    WITH CHECK (public.is_active_account());

CREATE OR REPLACE FUNCTION public.submit_account_appeal(p_reason TEXT)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_reason TEXT := btrim(coalesce(p_reason, ''));
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Debes iniciar sesión para apelar.' USING ERRCODE = '42501';
    END IF;
    IF char_length(v_reason) NOT BETWEEN 10 AND 2000 THEN
        RAISE EXCEPTION 'La apelación debe contener entre 10 y 2.000 caracteres.' USING ERRCODE = '22023';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.account_suspensions WHERE user_id = auth.uid()) THEN
        RAISE EXCEPTION 'Solo una cuenta suspendida puede presentar esta apelación.' USING ERRCODE = '42501';
    END IF;
    IF EXISTS (
        SELECT 1 FROM public.user_appeals
         WHERE user_id = auth.uid() AND status IN ('Pendiente', 'En revisión')
    ) THEN
        RAISE EXCEPTION 'Ya existe una apelación pendiente de revisión.' USING ERRCODE = '22023';
    END IF;
    INSERT INTO public.user_appeals (user_id, reason) VALUES (auth.uid(), v_reason);
    RETURN TRUE;
END;
$$;
REVOKE ALL ON FUNCTION public.submit_account_appeal(TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.submit_account_appeal(TEXT) TO authenticated;

CREATE OR REPLACE FUNCTION public.suspend_reported_user(p_report_id UUID, p_reason TEXT)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_role TEXT;
    v_target_id TEXT;
    v_report_status TEXT;
    v_moderator_id UUID := auth.uid();
    v_user_id UUID;
    v_reason TEXT := btrim(coalesce(p_reason, ''));
BEGIN
    SELECT role INTO v_role FROM public.profiles WHERE id = v_moderator_id;
    IF v_role IS DISTINCT FROM 'moderator' OR NOT public.is_active_account() THEN
        RAISE EXCEPTION 'Solo un moderador activo puede suspender cuentas.' USING ERRCODE = '42501';
    END IF;
    IF char_length(v_reason) NOT BETWEEN 1 AND 500 THEN
        RAISE EXCEPTION 'El motivo debe contener entre 1 y 500 caracteres.' USING ERRCODE = '22023';
    END IF;

    SELECT target_id, status INTO v_target_id, v_report_status
      FROM public.moderation_reports
     WHERE id = p_report_id AND target_type = 'Usuario'
     FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'No se encontró un reporte de usuario válido.' USING ERRCODE = 'P0002';
    END IF;
    IF v_report_status NOT IN ('Pendiente', 'En revisión') THEN
        RAISE EXCEPTION 'Solo se pueden sancionar reportes activos.' USING ERRCODE = '22023';
    END IF;
    IF v_target_id !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' THEN
        RAISE EXCEPTION 'El reporte no contiene un identificador de usuario válido.' USING ERRCODE = '22023';
    END IF;
    v_user_id := v_target_id::UUID;

    PERFORM 1 FROM public.profiles WHERE id = v_user_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'No se encontró el usuario denunciado.' USING ERRCODE = 'P0002';
    END IF;
    IF EXISTS (SELECT 1 FROM public.account_suspensions WHERE user_id = v_user_id) THEN
        RAISE EXCEPTION 'La cuenta ya está suspendida.' USING ERRCODE = '22023';
    END IF;

    INSERT INTO public.account_suspensions (user_id, source_report_id)
    VALUES (v_user_id, p_report_id);
    INSERT INTO public.moderation_sanctions
        (user_id, moderator_id, source_report_id, sanction_type, reason, status)
    VALUES
        (v_user_id, v_moderator_id, p_report_id, 'Suspensión de cuenta', v_reason, 'Activa');
    UPDATE public.moderation_reports SET status = 'Resuelto' WHERE id = p_report_id;

    RETURN TRUE;
END;
$$;
REVOKE ALL ON FUNCTION public.suspend_reported_user(UUID, TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.suspend_reported_user(UUID, TEXT) TO authenticated;

-- Mantiene fuera de RLS las funciones previas privilegiadas: solo un moderador
-- activo puede ejecutar acciones administrativas.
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
    IF v_role IS DISTINCT FROM 'moderator' OR NOT public.is_active_account() THEN
        RAISE EXCEPTION 'Solo un moderador activo puede actualizar reportes.' USING ERRCODE = '42501';
    END IF;
    UPDATE public.moderation_reports SET status = 'En revisión'
     WHERE id = p_report_id AND status = 'Pendiente'
     RETURNING reporter_id INTO v_reporter_id;
    IF v_reporter_id IS NULL THEN
        RAISE EXCEPTION 'El reporte no existe o ya no está pendiente.' USING ERRCODE = 'P0002';
    END IF;
    INSERT INTO public.user_notifications (user_id, title, message, source_report_id)
    VALUES (v_reporter_id, 'Tu reporte está en revisión', 'El equipo de moderación comenzó a investigar tu denuncia.', p_report_id);
    RETURN 'En revisión';
END;
$$;
REVOKE ALL ON FUNCTION public.mark_moderation_report_in_review(UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.mark_moderation_report_in_review(UUID) TO authenticated;

CREATE OR REPLACE FUNCTION public.set_reported_mission_hidden(p_report_id UUID, p_hidden BOOLEAN)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_role TEXT;
    v_target_id TEXT;
    v_report_status TEXT;
    v_hidden BOOLEAN;
BEGIN
    SELECT role INTO v_role FROM public.profiles WHERE id = auth.uid();
    IF v_role IS DISTINCT FROM 'moderator' OR NOT public.is_active_account() THEN
        RAISE EXCEPTION 'Solo un moderador activo puede cambiar la visibilidad.' USING ERRCODE = '42501';
    END IF;
    SELECT target_id, status INTO v_target_id, v_report_status
      FROM public.moderation_reports WHERE id = p_report_id AND target_type = 'Misión';
    IF NOT FOUND THEN RAISE EXCEPTION 'No se encontró un reporte de misión válido.' USING ERRCODE = 'P0002'; END IF;
    IF p_hidden AND v_report_status NOT IN ('Pendiente', 'En revisión') THEN
        RAISE EXCEPTION 'Solo se pueden ocultar misiones con reportes activos.' USING ERRCODE = '22023';
    END IF;
    IF v_target_id !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' THEN
        RAISE EXCEPTION 'El reporte no contiene un identificador de misión válido.' USING ERRCODE = '22023';
    END IF;
    UPDATE public.missions SET moderation_hidden = p_hidden WHERE id = v_target_id::UUID
        RETURNING moderation_hidden INTO v_hidden;
    IF NOT FOUND THEN RAISE EXCEPTION 'La misión reportada ya no existe.' USING ERRCODE = 'P0002'; END IF;
    RETURN v_hidden;
END;
$$;
REVOKE ALL ON FUNCTION public.set_reported_mission_hidden(UUID, BOOLEAN) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.set_reported_mission_hidden(UUID, BOOLEAN) TO authenticated;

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
    v_reporter_id UUID;
    v_title TEXT;
    v_reason TEXT := btrim(coalesce(p_reason, ''));
BEGIN
    SELECT role INTO v_role FROM public.profiles WHERE id = auth.uid();
    IF v_role IS DISTINCT FROM 'moderator' OR NOT public.is_active_account() THEN
        RAISE EXCEPTION 'Solo un moderador activo puede suspender misiones reportadas.' USING ERRCODE = '42501';
    END IF;
    IF char_length(v_reason) NOT BETWEEN 1 AND 500 THEN
        RAISE EXCEPTION 'El motivo debe contener entre 1 y 500 caracteres.' USING ERRCODE = '22023';
    END IF;
    SELECT target_id, status, reporter_id INTO v_target_id, v_report_status, v_reporter_id
      FROM public.moderation_reports WHERE id = p_report_id AND target_type = 'Misión';
    IF NOT FOUND THEN RAISE EXCEPTION 'No se encontró un reporte de misión válido.' USING ERRCODE = 'P0002'; END IF;
    IF v_report_status NOT IN ('Pendiente', 'En revisión') THEN
        RAISE EXCEPTION 'Solo se pueden suspender misiones con reportes activos.' USING ERRCODE = '22023';
    END IF;
    IF v_target_id !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' THEN
        RAISE EXCEPTION 'El reporte no contiene un identificador de misión válido.' USING ERRCODE = '22023';
    END IF;
    v_mission_id := v_target_id::UUID;
    UPDATE public.missions SET status = 'Suspendida', moderation_hidden = true
     WHERE id = v_mission_id AND status NOT IN ('Suspendida', 'Completada', 'Cancelada')
     RETURNING publisher_id, title INTO v_publisher_id, v_title;
    IF NOT FOUND THEN RAISE EXCEPTION 'La misión no existe, ya está suspendida o ya fue completada/cancelada.' USING ERRCODE = 'P0002'; END IF;
    INSERT INTO public.moderation_audit_log (moderator_id, report_id, mission_id, action, reason)
    VALUES (auth.uid(), p_report_id, v_mission_id, 'Misión suspendida', v_reason);
    INSERT INTO public.user_notifications (user_id, title, message, source_report_id)
    SELECT recipients.user_id, 'Misión suspendida por moderación',
           'La misión «' || v_title || '» fue suspendida. Las postulaciones activas se cancelaron. Motivo: ' || v_reason,
           p_report_id
      FROM (
          SELECT v_publisher_id AS user_id
          UNION SELECT v_reporter_id AS user_id
          UNION SELECT solver_id FROM public.applications WHERE mission_id = v_mission_id AND status IN ('Postulado', 'Aceptado')
      ) AS recipients WHERE recipients.user_id IS NOT NULL;
    UPDATE public.applications SET status = 'Cancelada por moderación'
     WHERE mission_id = v_mission_id AND status IN ('Postulado', 'Aceptado');
    RETURN TRUE;
END;
$$;
REVOKE ALL ON FUNCTION public.suspend_reported_mission(UUID, TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.suspend_reported_mission(UUID, TEXT) TO authenticated;
