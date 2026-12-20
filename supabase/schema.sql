-- ==========================================
-- 1. EXTENSIONES
-- ==========================================
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS postgis;

-- ==========================================
-- 2. TABLAS
-- ==========================================
-- Tabla de Perfiles
CREATE TABLE profiles (
    id UUID REFERENCES auth.users(id) ON DELETE CASCADE PRIMARY KEY,
    full_name TEXT NOT NULL, -- derivado: first_name || ' ' || last_name (lo escribe el trigger)
    first_name TEXT CONSTRAINT profiles_first_name_length CHECK (first_name IS NULL OR char_length(btrim(first_name)) BETWEEN 1 AND 60),
    last_name TEXT CONSTRAINT profiles_last_name_length CHECK (last_name IS NULL OR char_length(btrim(last_name)) BETWEEN 1 AND 60),
    avatar_url TEXT,
    -- Perfil público (cambio: supabase/changes/2026-11-18_profiles_public_fields.sql)
    nickname TEXT CONSTRAINT profiles_nickname_format CHECK (nickname IS NULL OR nickname ~ '^[A-Za-z0-9_]{3,20}$'),
    gender TEXT CONSTRAINT profiles_gender_values CHECK (gender IS NULL OR gender IN ('femenino', 'masculino', 'prefiero_no_decir')),
    description TEXT CONSTRAINT profiles_description_length CHECK (description IS NULL OR char_length(description) <= 280),
    avatar_id TEXT CONSTRAINT profiles_avatar_id_format CHECK (avatar_id IS NULL OR avatar_id ~ '^[a-z_]{1,30}$'),
    photo_url TEXT CONSTRAINT profiles_photo_url_origin CHECK (photo_url IS NULL OR position('/storage/v1/object/public/avatars/' || id::text || '/' in photo_url) > 0),
    profile_completed BOOLEAN GENERATED ALWAYS AS (
        nickname IS NOT NULL AND gender IS NOT NULL AND avatar_id IS NOT NULL AND photo_url IS NOT NULL
    ) STORED,
    role TEXT DEFAULT 'user' CHECK (role IN ('user', 'moderator')),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);

CREATE UNIQUE INDEX profiles_nickname_lower_key ON profiles (lower(nickname));

-- Datos personales del perfil (celular y fecha de nacimiento): solo visibles para su dueño.
-- Cambio: supabase/changes/2026-11-03_auth_profiles_privacy.sql
CREATE TABLE profile_private (
    id UUID REFERENCES profiles(id) ON DELETE CASCADE PRIMARY KEY,
    phone TEXT NOT NULL UNIQUE CONSTRAINT profile_private_phone_format CHECK (phone ~ '^3[0-9]{9}$'),
    birth_date DATE NOT NULL CONSTRAINT profile_private_adult CHECK (birth_date <= (current_date - interval '18 years')::date),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT now() NOT NULL
);
COMMENT ON TABLE profile_private IS 'Datos personales (celular, fecha de nacimiento). RLS: solo el dueño lee; solo el trigger handle_new_user escribe.';

-- Intentos fallidos de login por celular (Edge Function login-telefono; solo service role).
-- Cambio: supabase/changes/2026-11-03_login_attempts.sql
CREATE TABLE login_attempts (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    phone TEXT NOT NULL,
    client_ip INET,
    attempted_at TIMESTAMP WITH TIME ZONE DEFAULT now() NOT NULL
);
COMMENT ON TABLE login_attempts IS 'Intentos fallidos de login por celular. Solo service role.';
CREATE INDEX login_attempts_phone_idx ON login_attempts (phone, attempted_at DESC);
CREATE INDEX login_attempts_ip_idx ON login_attempts (client_ip, attempted_at DESC);

-- Tabla de Misiones
CREATE TABLE missions (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    publisher_id UUID REFERENCES profiles(id) ON DELETE CASCADE NOT NULL,
    title TEXT NOT NULL,
    description TEXT NOT NULL,
    category TEXT NULL,
    requirements TEXT NULL,
    modality TEXT CHECK (modality IN ('campo', 'remota')) NOT NULL,
    date_time TIMESTAMP WITH TIME ZONE NOT NULL,
    location GEOGRAPHY(POINT) NULL,
    meeting_point TEXT NULL,
    reward TEXT NULL,
    max_participants INTEGER DEFAULT 2,
    capacity_policy TEXT NOT NULL DEFAULT 'cerrar'
        CONSTRAINT missions_capacity_policy_check CHECK (capacity_policy IN ('cerrar', 'lista_espera')),
    status TEXT DEFAULT 'Publicada' CHECK (status IN ('Borrador', 'Publicada', 'Asignada', 'En progreso', 'Completada', 'Cancelada', 'Reportada', 'Suspendida')),
    moderation_hidden BOOLEAN DEFAULT false NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL,

    CONSTRAINT check_location_by_modality CHECK (
        (modality = 'campo' AND location IS NOT NULL) OR
        (modality = 'remota' AND location IS NULL)
    )
);
COMMENT ON COLUMN missions.meeting_point IS 'Punto de encuentro textual (solo misiones de campo)';
COMMENT ON COLUMN missions.reward IS 'Recompensa informativa sin pasarela de pago (HU-024)';
COMMENT ON COLUMN missions.capacity_policy IS
    'Acción al completar el cupo: cerrar postulaciones o mantener lista de espera (HU-037).';

-- Vista pública de misiones para consultas con ubicación aproximada y perfiles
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

-- Tabla de Postulaciones
CREATE TABLE applications (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    mission_id UUID REFERENCES missions(id) ON DELETE CASCADE NOT NULL,
    solver_id UUID REFERENCES profiles(id) ON DELETE CASCADE NOT NULL,
    status TEXT DEFAULT 'Postulado' CHECK (status IN ('Postulado', 'Aceptado', 'Rechazado', 'Cancelada por moderación', 'Abandonado')),
    applied_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL,
    CONSTRAINT unique_application UNIQUE (mission_id, solver_id)
);

-- Checklist de ejecución de la misión (HU-053): tareas creadas y marcadas por el publicador
CREATE TABLE mission_checklist_items (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    mission_id UUID REFERENCES missions(id) ON DELETE CASCADE NOT NULL,
    title TEXT NOT NULL CONSTRAINT checklist_title_length CHECK (char_length(btrim(title)) BETWEEN 1 AND 80),
    is_done BOOLEAN DEFAULT false NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);
CREATE INDEX mission_checklist_items_mission_idx ON mission_checklist_items (mission_id, created_at);

-- Pausas de la misión en ejecución (HU-054 a HU-056): las activa el publicador y las ven los aceptados
CREATE TABLE mission_pauses (
    mission_id UUID REFERENCES missions(id) ON DELETE CASCADE NOT NULL,
    kind TEXT NOT NULL CHECK (kind IN ('socializacion', 'hidratacion', 'respiracion', 'pausa_breve')),
    is_active BOOLEAN DEFAULT false NOT NULL,
    PRIMARY KEY (mission_id, kind)
);

-- Bitácora de la misión (HU - Evaluación y Cierre): relato del publicador y vivencias de participantes
CREATE TABLE mission_logbooks (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    mission_id UUID REFERENCES missions(id) ON DELETE CASCADE NOT NULL,
    author_id UUID REFERENCES profiles(id) ON DELETE CASCADE NOT NULL,
    role TEXT NOT NULL CHECK (role IN ('publicador', 'participante')),
    entry TEXT NOT NULL CONSTRAINT logbook_entry_not_empty CHECK (char_length(btrim(entry)) >= 1),
    participant_ids UUID[] DEFAULT '{}'::UUID[] NOT NULL,
    participant_names TEXT[] DEFAULT '{}'::TEXT[] NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL,
    CONSTRAINT unique_mission_author UNIQUE (mission_id, author_id)
);

-- Reportes de moderación (HU - Moderación y Seguridad)
CREATE TABLE moderation_reports (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    reporter_id UUID REFERENCES profiles(id) ON DELETE CASCADE NOT NULL,
    target_type TEXT NOT NULL CHECK (target_type IN ('Misión', 'Usuario', 'Comentario')),
    target_id TEXT NOT NULL,
    reason TEXT NOT NULL CONSTRAINT report_reason_not_empty CHECK (char_length(btrim(reason)) >= 1),
    details TEXT,
    priority TEXT DEFAULT 'Media' CHECK (priority IN ('Alta', 'Media', 'Baja')),
    status TEXT DEFAULT 'Pendiente' CHECK (status IN ('Pendiente', 'En revisión', 'Resuelto', 'Desestimado')),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);

-- Historial de acciones de moderación sobre cuentas de usuario.
CREATE TABLE moderation_sanctions (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    user_id UUID REFERENCES profiles(id) ON DELETE CASCADE NOT NULL,
    moderator_id UUID REFERENCES profiles(id) ON DELETE SET NULL,
    source_report_id UUID REFERENCES moderation_reports(id) ON DELETE SET NULL,
    sanction_type TEXT NOT NULL,
    reason TEXT NOT NULL CONSTRAINT sanction_reason_not_empty CHECK (char_length(btrim(reason)) >= 1),
    status TEXT DEFAULT 'Activa' NOT NULL CHECK (status IN ('Activa', 'Cumplida', 'Expirada', 'Revocada')),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX moderation_sanctions_user_created_idx ON moderation_sanctions (user_id, created_at DESC);

-- Apelaciones presentadas por usuarios con la cuenta suspendida.
CREATE TABLE user_appeals (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    user_id UUID REFERENCES profiles(id) ON DELETE CASCADE NOT NULL,
    reason TEXT NOT NULL CONSTRAINT user_appeals_reason_length CHECK (char_length(btrim(reason)) BETWEEN 10 AND 2000),
    status TEXT NOT NULL DEFAULT 'Pendiente' CHECK (status IN ('Pendiente', 'En revisión', 'Aceptada', 'Rechazada')),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    reviewer_id UUID REFERENCES profiles(id) ON DELETE SET NULL,
    response TEXT
);
CREATE INDEX user_appeals_user_created_idx ON user_appeals (user_id, created_at DESC);

-- Registro interno de cuentas suspendidas; no se expone en el perfil público.
CREATE TABLE account_suspensions (
    user_id UUID PRIMARY KEY REFERENCES profiles(id) ON DELETE CASCADE,
    source_report_id UUID REFERENCES moderation_reports(id) ON DELETE SET NULL,
    suspended_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);

-- Avisos personales de la aplicación, incluido el avance de reportes de moderación.
CREATE TABLE user_notifications (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    user_id UUID REFERENCES profiles(id) ON DELETE CASCADE NOT NULL,
    title TEXT NOT NULL,
    message TEXT NOT NULL,
    source_report_id UUID REFERENCES moderation_reports(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL,
    read_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX user_notifications_user_created_idx ON user_notifications (user_id, created_at DESC);

-- Bitácora inmutable de decisiones de moderación sobre misiones.
CREATE TABLE moderation_audit_log (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    moderator_id UUID REFERENCES profiles(id) ON DELETE SET NULL,
    report_id UUID REFERENCES moderation_reports(id) ON DELETE SET NULL,
    mission_id UUID REFERENCES missions(id) ON DELETE SET NULL,
    action TEXT NOT NULL,
    reason TEXT NOT NULL CONSTRAINT moderation_audit_reason_length CHECK (char_length(btrim(reason)) BETWEEN 1 AND 500),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);
CREATE INDEX moderation_audit_log_mission_created_idx ON moderation_audit_log (mission_id, created_at DESC);

-- Calificaciones al publicador (HU-124): un voto por solucionador y misión completada
CREATE TABLE publisher_ratings (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    mission_id UUID REFERENCES missions(id) ON DELETE CASCADE NOT NULL,
    solver_id UUID REFERENCES profiles(id) ON DELETE CASCADE NOT NULL,
    publisher_id UUID REFERENCES profiles(id) ON DELETE CASCADE NOT NULL,
    stars INTEGER NOT NULL CHECK (stars BETWEEN 1 AND 5),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL,
    CONSTRAINT unique_rating_per_solver_mission UNIQUE (mission_id, solver_id)
);
CREATE INDEX publisher_ratings_publisher_idx ON publisher_ratings (publisher_id);

-- ==========================================
-- 3. SEGURIDAD (RLS Y POLÍTICAS)
-- ==========================================
ALTER TABLE profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE missions ENABLE ROW LEVEL SECURITY;
ALTER TABLE applications ENABLE ROW LEVEL SECURITY;
ALTER TABLE mission_checklist_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE mission_pauses ENABLE ROW LEVEL SECURITY;
ALTER TABLE mission_logbooks ENABLE ROW LEVEL SECURITY;
ALTER TABLE publisher_ratings ENABLE ROW LEVEL SECURITY;
ALTER TABLE moderation_reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE moderation_sanctions ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_notifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE moderation_audit_log ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_appeals ENABLE ROW LEVEL SECURITY;
ALTER TABLE account_suspensions ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.account_suspensions FROM anon, authenticated;
ALTER TABLE profile_private ENABLE ROW LEVEL SECURITY;
ALTER TABLE login_attempts ENABLE ROW LEVEL SECURITY; -- sin políticas: solo service role

-- Perfiles
CREATE POLICY "Public profiles viewable" ON profiles FOR SELECT USING (true);
-- (Sin política de INSERT: los perfiles solo los crea el trigger handle_new_user)
CREATE POLICY "Users can update own profile" ON profiles FOR UPDATE USING (auth.uid() = id);

CREATE POLICY "Moderators read user appeals" ON user_appeals FOR SELECT TO authenticated
    USING (EXISTS (SELECT 1 FROM profiles p WHERE p.id = auth.uid() AND p.role = 'moderator'));

-- HU-012: desactivación lógica de cuentas (cambio: supabase/changes/2026-12-02_hu012_02_migracion.sql)
CREATE TABLE IF NOT EXISTS public.account_deactivations (
    user_id UUID PRIMARY KEY REFERENCES public.profiles(id) ON DELETE CASCADE,
    deactivated_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now()),
    deactivated_by UUID REFERENCES public.profiles(id) ON DELETE SET NULL, -- NULL = el propio usuario
    source_report_id UUID REFERENCES public.moderation_reports(id) ON DELETE SET NULL,
    reason TEXT
);
ALTER TABLE public.account_deactivations ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.account_deactivations FROM PUBLIC, anon, authenticated;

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
           AND NOT EXISTS (SELECT 1 FROM public.account_deactivations d WHERE d.user_id = p.id)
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
    SELECT CASE
        WHEN EXISTS (SELECT 1 FROM public.account_deactivations WHERE user_id = auth.uid()) THEN 'Desactivada'
        WHEN EXISTS (SELECT 1 FROM public.account_suspensions WHERE user_id = auth.uid()) THEN 'Suspendida'
        ELSE 'Activa'
    END;
$$;
REVOKE ALL ON FUNCTION public.get_my_account_status() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_my_account_status() TO authenticated;

DO $$
DECLARE v_table TEXT;
BEGIN
    FOREACH v_table IN ARRAY ARRAY[
        'profiles', 'profile_private', 'missions', 'applications',
        'mission_checklist_items', 'mission_pauses', 'mission_logbooks',
        'publisher_ratings', 'moderation_reports', 'moderation_sanctions',
        'user_notifications', 'moderation_audit_log'
    ] LOOP
        EXECUTE format('CREATE POLICY %I ON public.%I AS RESTRICTIVE FOR ALL TO authenticated USING (public.is_active_account()) WITH CHECK (public.is_active_account())', 'active_account_required_' || v_table, v_table);
    END LOOP;
END;
$$;

-- Datos privados: el dueño solo lee su propia fila
CREATE POLICY "Owner can read own private data" ON profile_private FOR SELECT TO authenticated USING (auth.uid() = id);

-- Misiones
CREATE POLICY "Published missions viewable" ON missions FOR SELECT
    USING (status NOT IN ('Borrador', 'Suspendida') AND (NOT moderation_hidden OR auth.uid() = publisher_id));
CREATE POLICY "Applicants can view their suspended missions" ON missions FOR SELECT TO authenticated
    USING (
        status = 'Suspendida'
        AND EXISTS (
            SELECT 1 FROM applications a
             WHERE a.mission_id = missions.id AND a.solver_id = auth.uid()
        )
    );
CREATE POLICY "Publishers can view own drafts" ON missions FOR SELECT TO authenticated USING (auth.uid() = publisher_id AND status = 'Borrador');
CREATE POLICY "Moderators can view all missions" ON missions FOR SELECT TO authenticated
    USING (EXISTS (SELECT 1 FROM profiles p WHERE p.id = auth.uid() AND p.role = 'moderator'));
CREATE POLICY "Publishers can insert missions" ON missions FOR INSERT WITH CHECK (auth.uid() = publisher_id);
CREATE POLICY "Publishers can update missions" ON missions FOR UPDATE USING (auth.uid() = publisher_id);

-- Postulaciones
CREATE POLICY "View applications based on role" ON applications FOR SELECT USING (auth.uid() = solver_id OR auth.uid() IN (SELECT publisher_id FROM missions WHERE id = mission_id));
CREATE POLICY "Moderators can view all applications" ON applications FOR SELECT TO authenticated
    USING (EXISTS (SELECT 1 FROM profiles p WHERE p.id = auth.uid() AND p.role = 'moderator'));
CREATE POLICY "Solvers can apply" ON applications FOR INSERT WITH CHECK (auth.uid() = solver_id);
CREATE POLICY "Solvers can delete own applications" ON applications FOR DELETE USING (auth.uid() = solver_id);
CREATE POLICY "Publishers can update application status" ON applications FOR UPDATE USING (auth.uid() IN (SELECT publisher_id FROM missions WHERE id = mission_id));

-- Checklist: solo el publicador de la misión lee y gestiona sus tareas
CREATE POLICY "Publishers manage own checklist" ON mission_checklist_items FOR ALL TO authenticated
    USING (auth.uid() IN (SELECT publisher_id FROM missions WHERE id = mission_id))
    WITH CHECK (auth.uid() IN (SELECT publisher_id FROM missions WHERE id = mission_id));

-- Pausas: el publicador las gestiona y los solucionadores aceptados las leen
CREATE POLICY "Publishers manage own pauses" ON mission_pauses FOR ALL TO authenticated
    USING (auth.uid() IN (SELECT publisher_id FROM missions WHERE id = mission_id))
    WITH CHECK (auth.uid() IN (SELECT publisher_id FROM missions WHERE id = mission_id));
CREATE POLICY "Accepted solvers read pauses" ON mission_pauses FOR SELECT TO authenticated
    USING (EXISTS (SELECT 1 FROM applications a WHERE a.mission_id = mission_pauses.mission_id AND a.solver_id = auth.uid() AND a.status = 'Aceptado'));

-- Bitácora: el publicador y los solucionadores aceptados gestionan sus entradas; lectura pública para el historial
CREATE POLICY "Publishers manage own logbooks" ON mission_logbooks FOR ALL TO authenticated
    USING (auth.uid() = author_id AND auth.uid() IN (SELECT publisher_id FROM missions WHERE id = mission_id))
    WITH CHECK (auth.uid() = author_id AND auth.uid() IN (SELECT publisher_id FROM missions WHERE id = mission_id));

CREATE POLICY "Accepted solvers insert logbooks" ON mission_logbooks FOR INSERT TO authenticated
    WITH CHECK (
        auth.uid() = author_id AND
        role = 'participante' AND
        EXISTS (
            SELECT 1 FROM applications
            WHERE mission_id = mission_logbooks.mission_id
              AND solver_id = auth.uid()
              AND status = 'Aceptado'
        )
    );

CREATE POLICY "Accepted solvers update own logbooks" ON mission_logbooks FOR UPDATE TO authenticated
    USING (auth.uid() = author_id)
    WITH CHECK (auth.uid() = author_id);

CREATE POLICY "Public logbooks viewable" ON mission_logbooks FOR SELECT USING (true);

-- Reportes de moderación: moderadores gestionan todos los reportes, usuarios crean reportes
CREATE POLICY "Moderators read all reports" ON moderation_reports FOR SELECT TO authenticated
    USING (EXISTS (SELECT 1 FROM profiles WHERE id = auth.uid() AND role = 'moderator'));

CREATE POLICY "Moderators update reports" ON moderation_reports FOR UPDATE TO authenticated
    USING (EXISTS (SELECT 1 FROM profiles WHERE id = auth.uid() AND role = 'moderator'))
    WITH CHECK (EXISTS (SELECT 1 FROM profiles WHERE id = auth.uid() AND role = 'moderator'));

CREATE POLICY "Moderators read sanctions" ON moderation_sanctions FOR SELECT TO authenticated
    USING (EXISTS (SELECT 1 FROM profiles WHERE id = auth.uid() AND role = 'moderator'));

CREATE POLICY "Moderators read moderation audit log" ON moderation_audit_log FOR SELECT TO authenticated
    USING (EXISTS (SELECT 1 FROM profiles WHERE id = auth.uid() AND role = 'moderator'));

CREATE POLICY "Users read own notifications" ON user_notifications FOR SELECT TO authenticated
    USING (auth.uid() = user_id);
CREATE POLICY "Users mark own notifications read" ON user_notifications FOR UPDATE TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

CREATE POLICY "Authenticated users create reports" ON moderation_reports FOR INSERT TO authenticated
    WITH CHECK (auth.uid() = reporter_id);

-- Calificaciones: inserta solo un participante aceptado de una misión completada; lectura pública para la reputación
CREATE POLICY "Solvers rate completed missions" ON publisher_ratings FOR INSERT TO authenticated
    WITH CHECK (
        auth.uid() = solver_id
        AND EXISTS (
            SELECT 1 FROM applications a
            JOIN missions m ON m.id = a.mission_id
            WHERE a.mission_id = publisher_ratings.mission_id
              AND a.solver_id = auth.uid()
              AND a.status = 'Aceptado'
              AND m.status = 'Completada'
              AND m.publisher_id = publisher_ratings.publisher_id
        )
    );
CREATE POLICY "Ratings viewable by everyone" ON publisher_ratings FOR SELECT USING (true);


-- configuración para evitar problemas de permisos
-- Permisos explícitos para la Data API (necesario desde Nov 2026)
GRANT SELECT ON public.missions TO anon, authenticated;
REVOKE UPDATE ON public.missions FROM anon, authenticated;
GRANT UPDATE (status, title, description, requirements, category, reward) ON public.missions TO authenticated;
GRANT SELECT ON public.profiles TO anon, authenticated;
GRANT SELECT ON public.applications TO anon, authenticated;
GRANT INSERT ON public.applications TO authenticated;
GRANT DELETE ON public.applications TO authenticated;
GRANT UPDATE (status) ON public.applications TO authenticated;
GRANT SELECT, INSERT, DELETE ON public.mission_checklist_items TO authenticated;
GRANT UPDATE (is_done) ON public.mission_checklist_items TO authenticated;
GRANT SELECT, INSERT ON public.mission_pauses TO authenticated;
GRANT UPDATE (is_active) ON public.mission_pauses TO authenticated;
GRANT SELECT, INSERT, UPDATE ON public.mission_logbooks TO authenticated;
GRANT SELECT ON public.publisher_ratings TO anon, authenticated;
GRANT INSERT ON public.publisher_ratings TO authenticated;
GRANT SELECT, INSERT, UPDATE ON public.moderation_reports TO authenticated;
REVOKE ALL ON public.moderation_sanctions FROM anon, authenticated;
GRANT SELECT ON public.moderation_sanctions TO authenticated;
REVOKE ALL ON public.moderation_audit_log FROM anon, authenticated;
GRANT SELECT ON public.moderation_audit_log TO authenticated;
REVOKE ALL ON public.user_appeals FROM anon, authenticated;
GRANT SELECT ON public.user_appeals TO authenticated;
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
    IF v_role IS DISTINCT FROM 'moderator' OR NOT public.is_active_account() THEN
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
        RAISE EXCEPTION 'Solo un moderador puede ocultar misiones reportadas.' USING ERRCODE = '42501';
    END IF;

    SELECT target_id, status INTO v_target_id, v_report_status
      FROM public.moderation_reports
     WHERE id = p_report_id AND target_type = 'Misión';
    IF NOT FOUND THEN
        RAISE EXCEPTION 'No se encontró un reporte de misión válido.' USING ERRCODE = 'P0002';
    END IF;
    IF p_hidden AND v_report_status NOT IN ('Pendiente', 'En revisión') THEN
        RAISE EXCEPTION 'Solo se pueden ocultar misiones con reportes activos.' USING ERRCODE = '22023';
    END IF;
    IF v_target_id !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' THEN
        RAISE EXCEPTION 'El reporte no contiene un identificador de misión válido.' USING ERRCODE = '22023';
    END IF;

    UPDATE public.missions SET moderation_hidden = p_hidden
     WHERE id = v_target_id::UUID
     RETURNING moderation_hidden INTO v_hidden;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'La misión reportada ya no existe.' USING ERRCODE = 'P0002';
    END IF;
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
    v_title TEXT;
    v_reporter_id UUID;
    v_reason TEXT := btrim(coalesce(p_reason, ''));
BEGIN
    SELECT role INTO v_role FROM public.profiles WHERE id = auth.uid();
    IF v_role IS DISTINCT FROM 'moderator' OR NOT public.is_active_account() THEN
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

-- Datos privados y intentos de login
REVOKE ALL ON public.profile_private FROM anon, authenticated;
GRANT SELECT ON public.profile_private TO authenticated;
REVOKE ALL ON public.login_attempts FROM anon, authenticated;


--reglas para la tabla de profiles
GRANT SELECT ON public.profiles TO anon, authenticated;
-- Edición del perfil público: solo estas columnas (cambio 2026-11-18_profiles_public_fields.sql)
GRANT UPDATE (nickname, gender, description, avatar_id, photo_url) ON public.profiles TO authenticated;
GRANT SELECT ON public.applications TO anon, authenticated;
-- ==========================================
-- 4. TRIGGER PARA AUTO-CREAR PERFILES (David - Auth)
-- ==========================================
-- Esta función se ejecuta cuando Supabase Auth registra un nuevo usuario.
-- Inserta de forma atómica en profiles y profile_private (cualquier fallo aborta el signUp).
-- Lee first_name, last_name, phone y birth_date (ISO) de raw_user_meta_data.
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.profiles (id, first_name, last_name, full_name, role)
  values (
    new.id,
    btrim(new.raw_user_meta_data ->> 'first_name'),
    btrim(new.raw_user_meta_data ->> 'last_name'),
    btrim(new.raw_user_meta_data ->> 'first_name') || ' ' || btrim(new.raw_user_meta_data ->> 'last_name'),
    'user'
  );

  insert into public.profile_private (id, phone, birth_date)
  values (
    new.id,
    new.raw_user_meta_data ->> 'phone',
    (new.raw_user_meta_data ->> 'birth_date')::date
  );

  return new;
end;
$$;

-- El trigger en sí
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute procedure public.handle_new_user();

-- ==========================================
-- 5. FUNCIONES AUXILIARES DE AUTH (HU-001 / HU-002)
-- ==========================================
-- Indica si un celular normalizado está libre (true) o ya registrado (false).
create or replace function public.telefono_disponible(p_telefono text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select not exists (select 1 from public.profile_private where phone = p_telefono);
$$;
comment on function public.telefono_disponible(text) is 'Indica si un celular está libre (true) o ya registrado (false).';
revoke execute on function public.telefono_disponible(text) from public;
grant execute on function public.telefono_disponible(text) to anon, authenticated;

-- Borra intentos de login de más de 1 día (invocada por la Edge Function login-telefono).
create or replace function public.purge_login_attempts()
returns void
language sql
security definer
set search_path = ''
as $$
  delete from public.login_attempts where attempted_at < now() - interval '1 day';
$$;
comment on function public.purge_login_attempts() is 'Borra intentos de login de más de 1 día. Solo service role.';
revoke execute on function public.purge_login_attempts() from public, anon, authenticated;

-- ==========================================
-- 6. PERFIL PÚBLICO Y FOTOS (perfil-configuracion)
-- ==========================================
-- Cambios: supabase/changes/2026-11-18_profiles_public_fields.sql y 2026-11-18_storage_avatars.sql
-- Indica si un nickname está libre (true); su propio nickname cuenta como libre.
create or replace function public.nickname_disponible(p_nickname text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select not exists (
    select 1 from public.profiles
    where lower(nickname) = lower(p_nickname)
      and id is distinct from auth.uid()
  );
$$;
comment on function public.nickname_disponible(text) is 'Indica si un nickname está libre (true); excluye al usuario actual.';
revoke execute on function public.nickname_disponible(text) from public, anon;
grant execute on function public.nickname_disponible(text) to authenticated;

-- Bucket público de fotos de perfil: máximo 2 MB, solo JPEG, ruta `{uid}/foto.jpg`.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('avatars', 'avatars', true, 2097152, array['image/jpeg'])
on conflict (id) do update
  set public = true, file_size_limit = 2097152, allowed_mime_types = array['image/jpeg'];

create policy "avatars_select_public" on storage.objects
  for select using (bucket_id = 'avatars');
create policy "avatars_insert_own_folder" on storage.objects
  for insert to authenticated
  with check (bucket_id = 'avatars' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "avatars_update_own_folder" on storage.objects
  for update to authenticated
  using (bucket_id = 'avatars' and (storage.foldername(name))[1] = auth.uid()::text)
  with check (bucket_id = 'avatars' and (storage.foldername(name))[1] = auth.uid()::text);

-- Estado de ánimo de los solucionadores en misiones en ejecución (HU-057)
-- Llave primaria propia: evita que PostgREST infiera una relación muchos a muchos entre missions y profiles.
CREATE TABLE mission_moods (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    mission_id UUID REFERENCES missions(id) ON DELETE CASCADE NOT NULL,
    solver_id UUID REFERENCES profiles(id) ON DELETE CASCADE NOT NULL,
    is_satisfied BOOLEAN DEFAULT true NOT NULL,
    CONSTRAINT mission_moods_one_per_solver UNIQUE (mission_id, solver_id)
);
ALTER TABLE mission_moods ENABLE ROW LEVEL SECURITY;
CREATE POLICY "Publishers read mission moods" ON mission_moods FOR SELECT TO authenticated
    USING (auth.uid() IN (SELECT publisher_id FROM missions WHERE id = mission_id));
CREATE POLICY "Solvers read own mood" ON mission_moods FOR SELECT TO authenticated
    USING (auth.uid() = solver_id);
CREATE POLICY "Accepted solvers report mood" ON mission_moods FOR INSERT TO authenticated
    WITH CHECK (auth.uid() = solver_id AND EXISTS (
        SELECT 1 FROM applications a JOIN missions m ON m.id = a.mission_id
         WHERE a.mission_id = mission_moods.mission_id AND a.solver_id = auth.uid()
           AND a.status = 'Aceptado' AND m.status = 'En progreso'));
CREATE POLICY "Accepted solvers update mood" ON mission_moods FOR UPDATE TO authenticated
    USING (auth.uid() = solver_id)
    WITH CHECK (auth.uid() = solver_id AND EXISTS (
        SELECT 1 FROM applications a JOIN missions m ON m.id = a.mission_id
         WHERE a.mission_id = mission_moods.mission_id AND a.solver_id = auth.uid()
           AND a.status = 'Aceptado' AND m.status = 'En progreso'));
GRANT SELECT, INSERT ON public.mission_moods TO authenticated;
GRANT UPDATE (is_satisfied) ON public.mission_moods TO authenticated;

-- Señales de progreso de los solucionadores (HU-058 y HU-059); son informativas
CREATE TABLE mission_progress_signals (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    mission_id UUID REFERENCES missions(id) ON DELETE CASCADE NOT NULL,
    solver_id UUID REFERENCES profiles(id) ON DELETE CASCADE NOT NULL,
    kind TEXT NOT NULL CHECK (kind IN ('positivo', 'negativo')),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);
CREATE INDEX mission_progress_signals_mission_idx ON mission_progress_signals (mission_id, created_at DESC);
ALTER TABLE mission_progress_signals ENABLE ROW LEVEL SECURITY;
CREATE POLICY "Publishers read progress signals" ON mission_progress_signals FOR SELECT TO authenticated
    USING (auth.uid() IN (SELECT publisher_id FROM missions WHERE id = mission_id));
CREATE POLICY "Accepted solvers send progress signals" ON mission_progress_signals FOR INSERT TO authenticated
    WITH CHECK (auth.uid() = solver_id AND EXISTS (
        SELECT 1 FROM applications a JOIN missions m ON m.id = a.mission_id
         WHERE a.mission_id = mission_progress_signals.mission_id AND a.solver_id = auth.uid()
           AND a.status = 'Aceptado' AND m.status = 'En progreso'));
GRANT SELECT ON public.mission_progress_signals TO authenticated;
GRANT INSERT (mission_id, solver_id, kind) ON public.mission_progress_signals TO authenticated;

-- Hora del último cambio de ánimo, para las alertas del panel (HU-061)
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

-- Solicitudes de rendición anticipada (HU-062)
CREATE TABLE IF NOT EXISTS public.mission_surrender_requests (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    mission_id UUID REFERENCES public.missions(id) ON DELETE CASCADE NOT NULL,
    status TEXT DEFAULT 'abierta' NOT NULL CHECK (status IN ('abierta', 'aprobada', 'rechazada')),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);
-- Solo puede haber una votación abierta por misión.
CREATE UNIQUE INDEX IF NOT EXISTS mission_surrender_one_open_idx
    ON public.mission_surrender_requests (mission_id) WHERE status = 'abierta';

ALTER TABLE public.mission_surrender_requests ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Participants read surrender requests" ON public.mission_surrender_requests;
CREATE POLICY "Participants read surrender requests" ON public.mission_surrender_requests
    FOR SELECT TO authenticated
    USING (
        auth.uid() IN (SELECT publisher_id FROM public.missions WHERE id = mission_id)
        OR EXISTS (SELECT 1 FROM public.applications a
                    WHERE a.mission_id = mission_surrender_requests.mission_id
                      AND a.solver_id = auth.uid() AND a.status = 'Aceptado'));

DROP POLICY IF EXISTS "Publishers request surrender" ON public.mission_surrender_requests;
CREATE POLICY "Publishers request surrender" ON public.mission_surrender_requests
    FOR INSERT TO authenticated
    WITH CHECK (EXISTS (
        SELECT 1 FROM public.missions m
         WHERE m.id = mission_surrender_requests.mission_id AND m.publisher_id = auth.uid()
           AND m.status = 'En progreso'));

-- El cliente solo indica la misión: el estado y la fecha los fija la base de datos.
GRANT SELECT ON public.mission_surrender_requests TO authenticated;
GRANT INSERT (mission_id) ON public.mission_surrender_requests TO authenticated;

-- Votos de rendición anticipada y resolución de la votación (HU-063)
CREATE TABLE IF NOT EXISTS public.mission_surrender_votes (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    request_id UUID REFERENCES public.mission_surrender_requests(id) ON DELETE CASCADE NOT NULL,
    solver_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE NOT NULL,
    approves BOOLEAN NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL,
    CONSTRAINT mission_surrender_one_vote_per_solver UNIQUE (request_id, solver_id)
);

ALTER TABLE public.mission_surrender_votes ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Read surrender votes" ON public.mission_surrender_votes;
CREATE POLICY "Read surrender votes" ON public.mission_surrender_votes FOR SELECT TO authenticated
    USING (
        auth.uid() = solver_id
        OR EXISTS (SELECT 1 FROM public.mission_surrender_requests r JOIN public.missions m ON m.id = r.mission_id
                    WHERE r.id = mission_surrender_votes.request_id AND m.publisher_id = auth.uid()));

DROP POLICY IF EXISTS "Accepted solvers vote surrender" ON public.mission_surrender_votes;
CREATE POLICY "Accepted solvers vote surrender" ON public.mission_surrender_votes FOR INSERT TO authenticated
    WITH CHECK (auth.uid() = solver_id AND EXISTS (
        SELECT 1 FROM public.mission_surrender_requests r
          JOIN public.missions m ON m.id = r.mission_id
          JOIN public.applications a ON a.mission_id = r.mission_id
         WHERE r.id = mission_surrender_votes.request_id AND r.status = 'abierta' AND m.status = 'En progreso'
           AND a.solver_id = auth.uid() AND a.status = 'Aceptado'));

-- Cuenta los votos y resuelve la votación: con el 70% la misión queda cancelada y,
-- cuando ese porcentaje ya es imposible, la solicitud se rechaza.
CREATE OR REPLACE FUNCTION public.resolve_mission_surrender()
RETURNS TRIGGER LANGUAGE plpgsql SECURITY DEFINER SET search_path = '' AS $resolve$
DECLARE
    target_mission UUID;
    solvers INTEGER;
    approvals INTEGER;
    rejections INTEGER;
    needed INTEGER;
BEGIN
    -- El bloqueo evita que dos votos simultáneos cuenten por separado.
    SELECT r.mission_id INTO target_mission FROM public.mission_surrender_requests r
     WHERE r.id = NEW.request_id AND r.status = 'abierta' FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'La votación ya está cerrada.';
    END IF;

    SELECT count(*), count(*) FILTER (WHERE v.approves), count(*) FILTER (WHERE NOT v.approves)
      INTO solvers, approvals, rejections
      FROM public.applications a
      LEFT JOIN public.mission_surrender_votes v ON v.request_id = NEW.request_id AND v.solver_id = a.solver_id
     WHERE a.mission_id = target_mission AND a.status = 'Aceptado';

    needed := (solvers * 70 + 99) / 100;

    IF approvals >= needed THEN
        UPDATE public.missions SET status = 'Cancelada' WHERE id = target_mission AND status = 'En progreso';
        UPDATE public.mission_surrender_requests SET status = 'aprobada' WHERE id = NEW.request_id;
    ELSIF solvers - rejections < needed THEN
        UPDATE public.mission_surrender_requests SET status = 'rechazada' WHERE id = NEW.request_id;
    END IF;
    RETURN NULL;
END
$resolve$;

REVOKE ALL ON FUNCTION public.resolve_mission_surrender() FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS mission_surrender_votes_resolve ON public.mission_surrender_votes;
CREATE TRIGGER mission_surrender_votes_resolve AFTER INSERT ON public.mission_surrender_votes
    FOR EACH ROW EXECUTE FUNCTION public.resolve_mission_surrender();

GRANT SELECT ON public.mission_surrender_votes TO authenticated;
GRANT INSERT (request_id, solver_id, approves) ON public.mission_surrender_votes TO authenticated;

-- HU-098/HU-099: reportar misión o usuario (cambio: supabase/changes/2026-12-02_hu098_02_migracion.sql)
CREATE UNIQUE INDEX IF NOT EXISTS moderation_reports_open_unique
ON public.moderation_reports (reporter_id, target_type, target_id)
WHERE status IN ('Pendiente', 'En revisión');

CREATE OR REPLACE FUNCTION public.submit_moderation_report(
    p_target_type text,
    p_target_id uuid,
    p_reason text,
    p_details text
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $submit$
DECLARE
    v_uid uuid := auth.uid();
    v_details text := NULLIF(btrim(COALESCE(p_details, '')), '');
    v_priority text;
    v_id uuid;
BEGIN
    IF v_uid IS NULL OR NOT public.is_active_account() THEN
        RAISE EXCEPTION 'Sesión no válida' USING ERRCODE = '42501';
    END IF;

    IF p_target_type IS NULL OR p_target_type NOT IN ('Misión', 'Usuario') OR p_target_id IS NULL THEN
        RAISE EXCEPTION 'Lo que intentas reportar no es válido';
    END IF;

    IF p_reason IS NULL OR btrim(p_reason) = '' THEN
        RAISE EXCEPTION 'Selecciona un motivo';
    END IF;

    IF (p_target_type = 'Misión' AND p_reason NOT IN
            ('Información falsa', 'Estafa o fraude', 'Actividad peligrosa', 'Contenido inapropiado', 'Otro'))
       OR (p_target_type = 'Usuario' AND p_reason NOT IN
            ('Conducta irrespetuosa', 'Acoso', 'Suplantación', 'Comportamiento peligroso', 'Otro')) THEN
        RAISE EXCEPTION 'Selecciona un motivo';
    END IF;

    IF p_reason = 'Otro' AND (v_details IS NULL OR char_length(v_details) < 10) THEN
        RAISE EXCEPTION 'Describe el motivo (mínimo 10 caracteres)';
    END IF;

    IF v_details IS NOT NULL AND char_length(v_details) > 500 THEN
        RAISE EXCEPTION 'La descripción no puede superar 500 caracteres';
    END IF;

    IF p_target_type = 'Usuario' THEN
        IF p_target_id = v_uid THEN
            RAISE EXCEPTION 'No puedes reportarte a ti mismo';
        END IF;
        IF NOT EXISTS (SELECT 1 FROM public.profiles AS p WHERE p.id = p_target_id) THEN
            RAISE EXCEPTION 'Lo que intentas reportar ya no está disponible';
        END IF;
    ELSE
        IF NOT EXISTS (SELECT 1 FROM public.missions AS m WHERE m.id = p_target_id) THEN
            RAISE EXCEPTION 'Lo que intentas reportar ya no está disponible';
        END IF;
        IF EXISTS (SELECT 1 FROM public.missions AS m WHERE m.id = p_target_id AND m.publisher_id = v_uid) THEN
            RAISE EXCEPTION 'No puedes reportar tu propia misión';
        END IF;
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.moderation_reports AS r
        WHERE r.reporter_id = v_uid
          AND r.target_type = p_target_type
          AND r.target_id = p_target_id::text
          AND r.status IN ('Pendiente', 'En revisión')
    ) THEN
        RAISE EXCEPTION 'Ya tienes un reporte abierto sobre esto';
    END IF;

    v_priority := CASE
        WHEN p_reason IN ('Actividad peligrosa', 'Comportamiento peligroso', 'Acoso') THEN 'Alta'
        ELSE 'Media'
    END;

    INSERT INTO public.moderation_reports (reporter_id, target_type, target_id, reason, details, priority, status)
    VALUES (v_uid, p_target_type, p_target_id::text, p_reason, v_details, v_priority, 'Pendiente')
    RETURNING id INTO v_id;

    RETURN v_id;
END;
$submit$;

COMMENT ON FUNCTION public.submit_moderation_report(text, uuid, text, text)
IS 'HU-098/HU-099: registra un reporte de misión o usuario con las reglas de negocio en el servidor';

REVOKE ALL ON FUNCTION public.submit_moderation_report(text, uuid, text, text)
FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.submit_moderation_report(text, uuid, text, text)
TO authenticated;

-- HU-103: Mis reportes (cambio: supabase/changes/2026-12-02_hu103_02_migracion.sql)
CREATE OR REPLACE FUNCTION public.get_my_reports()
RETURNS TABLE (
    id uuid,
    target_type text,
    target_label text,
    reason text,
    public_status text,
    created_at timestamptz
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $get$
BEGIN
    IF auth.uid() IS NULL OR NOT public.is_active_account() THEN
        RAISE EXCEPTION 'Sesión no válida' USING ERRCODE = '42501';
    END IF;

    RETURN QUERY
    SELECT
        r.id,
        r.target_type,
        COALESCE(
            CASE r.target_type
                WHEN 'Misión' THEN (
                    SELECT m.title
                    FROM public.missions AS m
                    WHERE r.target_id ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
                      AND m.id = r.target_id::uuid
                )
                WHEN 'Usuario' THEN (
                    SELECT COALESCE(NULLIF(btrim(p.nickname), ''), NULLIF(btrim(p.full_name), ''), 'Usuario')
                    FROM public.profiles AS p
                    WHERE r.target_id ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
                      AND p.id = r.target_id::uuid
                )
            END,
            'Contenido no disponible'
        ) AS target_label,
        r.reason,
        CASE r.status
            WHEN 'En revisión' THEN 'En revisión por moderación'
            WHEN 'Resuelto' THEN 'Resuelto'
            WHEN 'Desestimado' THEN 'Resuelto'
            ELSE 'Recibido'
        END AS public_status,
        r.created_at
    FROM public.moderation_reports AS r
    WHERE r.reporter_id = auth.uid()
    ORDER BY r.created_at DESC;
END;
$get$;

COMMENT ON FUNCTION public.get_my_reports()
IS 'HU-103: reportes enviados por el usuario actual con estado público; no expone prioridad ni sanciones';

REVOKE ALL ON FUNCTION public.get_my_reports() FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_my_reports() TO authenticated;

-- HU-074: abandono voluntario de una misión en curso. El estado 'Abandonado' se agrega al CHECK de applications
-- (constraint applications_status_check, ver arriba). Sin columnas ni grants nuevos en applications.
-- Registro de la hora del abandono; los clientes solo leen, las escrituras pasan por el RPC.
CREATE TABLE public.mission_abandonments (
    application_id UUID PRIMARY KEY REFERENCES public.applications(id) ON DELETE CASCADE,
    mission_id UUID NOT NULL REFERENCES public.missions(id) ON DELETE CASCADE,
    solver_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    abandoned_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX mission_abandonments_mission_idx ON public.mission_abandonments (mission_id);

ALTER TABLE public.mission_abandonments ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Solver or publisher reads abandonments" ON public.mission_abandonments
    FOR SELECT TO authenticated
    USING (
        solver_id = auth.uid()
        OR EXISTS (
            SELECT 1 FROM public.missions AS m
            WHERE m.id = mission_abandonments.mission_id AND m.publisher_id = auth.uid()
        )
    );

CREATE POLICY active_account_required_mission_abandonments ON public.mission_abandonments
    AS RESTRICTIVE FOR ALL TO authenticated
    USING (public.is_active_account())
    WITH CHECK (public.is_active_account());

REVOKE ALL ON public.mission_abandonments FROM PUBLIC, anon, authenticated;
GRANT SELECT ON public.mission_abandonments TO authenticated;

-- 3) RPC: valida, cambia el estado, registra, notifica y reevalúa una rendición abierta.
CREATE FUNCTION public.abandon_mission(p_application_id UUID)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $abandon$
DECLARE
    v_app RECORD;
    v_mission RECORD;
    v_name TEXT;
    v_request_id UUID;
    v_solvers INTEGER;
    v_approvals INTEGER;
    v_rejections INTEGER;
    v_needed INTEGER;
BEGIN
    IF auth.uid() IS NULL OR NOT public.is_active_account() THEN
        RAISE EXCEPTION 'Tu cuenta no está activa' USING ERRCODE = '42501';
    END IF;

    SELECT a.id, a.mission_id, a.solver_id, a.status INTO v_app
    FROM public.applications AS a
    WHERE a.id = p_application_id
    FOR UPDATE;

    IF NOT FOUND OR v_app.solver_id <> auth.uid() THEN
        RAISE EXCEPTION 'Esta postulación no te pertenece' USING ERRCODE = '42501';
    END IF;

    SELECT m.title, m.publisher_id, m.status INTO v_mission
    FROM public.missions AS m
    WHERE m.id = v_app.mission_id
    FOR SHARE;

    IF v_app.status <> 'Aceptado' OR v_mission.status IS DISTINCT FROM 'En progreso' THEN
        RAISE EXCEPTION 'Solo puedes abandonar una misión en progreso' USING ERRCODE = 'P0001';
    END IF;

    UPDATE public.applications SET status = 'Abandonado' WHERE id = v_app.id;

    INSERT INTO public.mission_abandonments (application_id, mission_id, solver_id)
    VALUES (v_app.id, v_app.mission_id, v_app.solver_id);

    SELECT COALESCE(NULLIF(btrim(p.nickname), ''), NULLIF(btrim(p.full_name), ''), 'Un participante') INTO v_name
    FROM public.profiles AS p
    WHERE p.id = v_app.solver_id;

    INSERT INTO public.user_notifications (user_id, title, message, source_report_id)
    VALUES (
        v_mission.publisher_id,
        'Un participante abandonó la misión',
        COALESCE(v_name, 'Un participante') || ' abandonó la misión «' || v_mission.title || '».',
        NULL
    );

    -- Reevalúa una votación de rendición abierta con la misma fórmula de resolve_mission_surrender().
    -- Si no queda ningún solucionador aceptado, la solicitud se deja abierta.
    SELECT r.id INTO v_request_id
    FROM public.mission_surrender_requests AS r
    WHERE r.mission_id = v_app.mission_id AND r.status = 'abierta'
    FOR UPDATE;

    IF FOUND THEN
        SELECT count(*), count(*) FILTER (WHERE v.approves), count(*) FILTER (WHERE NOT v.approves)
          INTO v_solvers, v_approvals, v_rejections
        FROM public.applications AS a
        LEFT JOIN public.mission_surrender_votes AS v ON v.request_id = v_request_id AND v.solver_id = a.solver_id
        WHERE a.mission_id = v_app.mission_id AND a.status = 'Aceptado';

        IF v_solvers > 0 THEN
            v_needed := (v_solvers * 70 + 99) / 100;
            IF v_approvals >= v_needed THEN
                UPDATE public.missions SET status = 'Cancelada' WHERE id = v_app.mission_id AND status = 'En progreso';
                UPDATE public.mission_surrender_requests SET status = 'aprobada' WHERE id = v_request_id;
            ELSIF v_solvers - v_rejections < v_needed THEN
                UPDATE public.mission_surrender_requests SET status = 'rechazada' WHERE id = v_request_id;
            END IF;
        END IF;
    END IF;
END;
$abandon$;

COMMENT ON FUNCTION public.abandon_mission(UUID)
IS 'HU-074: el solucionador Aceptado abandona una misión En progreso; registra, notifica al publicador y reevalúa la rendición abierta';

REVOKE ALL ON FUNCTION public.abandon_mission(UUID) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.abandon_mission(UUID) TO authenticated;

NOTIFY pgrst, 'reload schema';

-- HU-073: botón de pánico (supabase/changes/2026-12-02_hu073_*)
-- 1) Tabla de alertas.
CREATE TABLE public.mission_panic_alerts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    mission_id UUID NOT NULL REFERENCES public.missions(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION,
    accuracy_m REAL,
    status TEXT NOT NULL DEFAULT 'Abierta' CHECK (status IN ('Abierta', 'Atendida')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT mission_panic_alerts_lat_range CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    CONSTRAINT mission_panic_alerts_lon_range CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180),
    CONSTRAINT mission_panic_alerts_coords_pair CHECK ((latitude IS NULL) = (longitude IS NULL))
);

CREATE INDEX mission_panic_alerts_status_created_idx ON public.mission_panic_alerts (status, created_at DESC);

ALTER TABLE public.mission_panic_alerts ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Users read own panic alerts" ON public.mission_panic_alerts
    FOR SELECT TO authenticated
    USING (user_id = auth.uid());

CREATE POLICY "Moderators read panic alerts" ON public.mission_panic_alerts
    FOR SELECT TO authenticated
    USING (EXISTS (SELECT 1 FROM public.profiles WHERE id = auth.uid() AND role = 'moderator'));

CREATE POLICY active_account_required_mission_panic_alerts ON public.mission_panic_alerts
    AS RESTRICTIVE FOR ALL TO authenticated
    USING (public.is_active_account())
    WITH CHECK (public.is_active_account());

REVOKE ALL ON public.mission_panic_alerts FROM PUBLIC, anon, authenticated;
GRANT SELECT ON public.mission_panic_alerts TO authenticated;

-- 2) RPC de envío. Un reenvío del mismo usuario en la misma misión dentro de 60 s devuelve la alerta ya
--    registrada sin duplicarla ni volver a notificar (reintentos y dobles toques).
CREATE FUNCTION public.send_panic_alert(
    p_mission_id UUID,
    p_latitude DOUBLE PRECISION DEFAULT NULL,
    p_longitude DOUBLE PRECISION DEFAULT NULL,
    p_accuracy_m REAL DEFAULT NULL
)
RETURNS UUID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $panic$
DECLARE
    v_uid UUID := auth.uid();
    v_mission RECORD;
    v_participates BOOLEAN;
    v_name TEXT;
    v_alert_id UUID;
BEGIN
    IF v_uid IS NULL OR NOT public.is_active_account() THEN
        RAISE EXCEPTION 'Tu cuenta no está activa' USING ERRCODE = '42501';
    END IF;

    SELECT m.title, m.publisher_id, m.status INTO v_mission
    FROM public.missions AS m
    WHERE m.id = p_mission_id;

    v_participates := FOUND AND (
        v_mission.publisher_id = v_uid
        OR EXISTS (
            SELECT 1 FROM public.applications AS a
            WHERE a.mission_id = p_mission_id AND a.solver_id = v_uid AND a.status = 'Aceptado'
        )
    );

    IF NOT v_participates THEN
        RAISE EXCEPTION 'Solo los participantes de la misión pueden enviar alertas' USING ERRCODE = '42501';
    END IF;

    IF v_mission.status IS DISTINCT FROM 'En progreso' THEN
        RAISE EXCEPTION 'La misión no está en progreso' USING ERRCODE = 'P0001';
    END IF;

    IF (p_latitude IS NULL) <> (p_longitude IS NULL) THEN
        RAISE EXCEPTION 'La ubicación de la alerta es inválida' USING ERRCODE = '22023';
    END IF;

    SELECT x.id INTO v_alert_id
    FROM public.mission_panic_alerts AS x
    WHERE x.mission_id = p_mission_id AND x.user_id = v_uid AND x.created_at > now() - interval '60 seconds'
    ORDER BY x.created_at DESC
    LIMIT 1;

    IF v_alert_id IS NOT NULL THEN
        RETURN v_alert_id;
    END IF;

    INSERT INTO public.mission_panic_alerts (mission_id, user_id, latitude, longitude, accuracy_m)
    VALUES (p_mission_id, v_uid, p_latitude, p_longitude, p_accuracy_m)
    RETURNING id INTO v_alert_id;

    SELECT COALESCE(NULLIF(btrim(p.nickname), ''), NULLIF(btrim(p.full_name), ''), 'Un participante') INTO v_name
    FROM public.profiles AS p
    WHERE p.id = v_uid;

    INSERT INTO public.user_notifications (user_id, title, message, source_report_id)
    SELECT p.id,
           'Alerta de emergencia',
           COALESCE(v_name, 'Un participante') || ' activó el botón de pánico en «' || v_mission.title || '»',
           NULL
    FROM public.profiles AS p
    WHERE p.role = 'moderator';

    RETURN v_alert_id;
END;
$panic$;

COMMENT ON FUNCTION public.send_panic_alert(UUID, DOUBLE PRECISION, DOUBLE PRECISION, REAL)
IS 'HU-073: el participante (Aceptado o publicador) de una misión En progreso envía una alerta de pánico y se notifica a los moderadores';

REVOKE ALL ON FUNCTION public.send_panic_alert(UUID, DOUBLE PRECISION, DOUBLE PRECISION, REAL) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.send_panic_alert(UUID, DOUBLE PRECISION, DOUBLE PRECISION, REAL) TO authenticated;

-- 3) RPC de lectura para moderación: alertas Abiertas, la más reciente primero, con usuario y misión.
CREATE FUNCTION public.get_open_panic_alerts()
RETURNS TABLE (
    id UUID,
    mission_id UUID,
    mission_title TEXT,
    user_id UUID,
    user_name TEXT,
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION,
    accuracy_m REAL,
    created_at TIMESTAMPTZ
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $open$
BEGIN
    IF auth.uid() IS NULL OR NOT public.is_active_account()
       OR NOT EXISTS (SELECT 1 FROM public.profiles AS pr WHERE pr.id = auth.uid() AND pr.role = 'moderator') THEN
        RAISE EXCEPTION 'Solo moderación puede ver las alertas' USING ERRCODE = '42501';
    END IF;

    RETURN QUERY
    SELECT a.id, a.mission_id, m.title, a.user_id,
           COALESCE(NULLIF(btrim(p.nickname), ''), NULLIF(btrim(p.full_name), ''), 'Usuario'),
           a.latitude, a.longitude, a.accuracy_m, a.created_at
    FROM public.mission_panic_alerts AS a
    JOIN public.missions AS m ON m.id = a.mission_id
    JOIN public.profiles AS p ON p.id = a.user_id
    WHERE a.status = 'Abierta'
    ORDER BY a.created_at DESC;
END;
$open$;

COMMENT ON FUNCTION public.get_open_panic_alerts()
IS 'HU-073: alertas de pánico Abiertas (solo moderadores), más reciente primero';

REVOKE ALL ON FUNCTION public.get_open_panic_alerts() FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_open_panic_alerts() TO authenticated;

NOTIFY pgrst, 'reload schema';

-- HU-012: desactivación lógica de cuenta
-- 4) Lógica común (sin grant a clientes): registra, anonimiza y borra los datos personales privados.
--    Misiones, postulaciones, bitácoras y reportes se conservan.
CREATE OR REPLACE FUNCTION public.deactivate_account_internal(
    p_user_id UUID, p_actor UUID, p_report_id UUID, p_reason TEXT
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
    PERFORM 1 FROM public.profiles WHERE id = p_user_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'No se encontró el usuario.' USING ERRCODE = 'P0002';
    END IF;
    IF EXISTS (SELECT 1 FROM public.account_deactivations WHERE user_id = p_user_id) THEN
        RAISE EXCEPTION 'La cuenta ya está desactivada.' USING ERRCODE = '22023';
    END IF;

    INSERT INTO public.account_deactivations (user_id, deactivated_by, source_report_id, reason)
    VALUES (p_user_id, p_actor, p_report_id, p_reason);

    UPDATE public.profiles
       SET full_name = 'Usuario eliminado',
           first_name = NULL,
           last_name = NULL,
           nickname = NULL,
           description = NULL,
           gender = NULL,
           avatar_id = NULL,
           photo_url = NULL,
           avatar_url = NULL
     WHERE id = p_user_id;

    -- El celular es NOT NULL/UNIQUE en esa tabla: se elimina la fila completa (celular y fecha de nacimiento).
    DELETE FROM public.profile_private WHERE id = p_user_id;

    RETURN TRUE;
END;
$$;
REVOKE ALL ON FUNCTION public.deactivate_account_internal(UUID, UUID, UUID, TEXT) FROM PUBLIC, anon, authenticated;

-- 5) Desactivación propia. La contraseña se revalida en la app (reautenticación de HU-010) antes de llamar.
CREATE OR REPLACE FUNCTION public.deactivate_my_account()
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_uid UUID := auth.uid();
BEGIN
    IF v_uid IS NULL OR NOT public.is_active_account() THEN
        RAISE EXCEPTION 'Debes iniciar sesión con una cuenta activa.' USING ERRCODE = '42501';
    END IF;
    IF EXISTS (SELECT 1 FROM public.missions WHERE publisher_id = v_uid AND status = 'En progreso')
       OR EXISTS (
           SELECT 1 FROM public.applications AS a
           JOIN public.missions AS m ON m.id = a.mission_id
           WHERE a.solver_id = v_uid AND a.status = 'Aceptado' AND m.status = 'En progreso'
       ) THEN
        RAISE EXCEPTION 'No puedes desactivar tu cuenta mientras tengas misiones en progreso' USING ERRCODE = '22023';
    END IF;
    RETURN public.deactivate_account_internal(v_uid, NULL, NULL, NULL);
END;
$$;
REVOKE ALL ON FUNCTION public.deactivate_my_account() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.deactivate_my_account() TO authenticated;

-- 6) Desactivación por moderador (sin contraseña ni bloqueo por misiones).
CREATE OR REPLACE FUNCTION public.moderator_deactivate_account(p_report_id UUID, p_reason TEXT)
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
        RAISE EXCEPTION 'Solo moderación puede desactivar cuentas' USING ERRCODE = '42501';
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
    IF v_user_id = v_moderator_id THEN
        RAISE EXCEPTION 'No puedes desactivar tu propia cuenta desde moderación.' USING ERRCODE = '22023';
    END IF;

    PERFORM public.deactivate_account_internal(v_user_id, v_moderator_id, p_report_id, v_reason);
    INSERT INTO public.moderation_sanctions
        (user_id, moderator_id, source_report_id, sanction_type, reason, status)
    VALUES
        (v_user_id, v_moderator_id, p_report_id, 'Desactivación de cuenta', v_reason, 'Activa');
    UPDATE public.moderation_reports SET status = 'Resuelto' WHERE id = p_report_id;

    RETURN TRUE;
END;
$$;
REVOKE ALL ON FUNCTION public.moderator_deactivate_account(UUID, TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.moderator_deactivate_account(UUID, TEXT) TO authenticated;

-- 7) La app borra {uid}/foto.jpg antes del RPC (si falla, continúa).
DROP POLICY IF EXISTS "avatars_delete_own" ON storage.objects;
CREATE POLICY "avatars_delete_own" ON storage.objects
    FOR DELETE TO authenticated
    USING (bucket_id = 'avatars' AND (storage.foldername(name))[1] = auth.uid()::text);


-- ==========================================
-- Traído de develop (moderación: desestimar reporte; foro y consultas de misión)
-- ==========================================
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

-- ==========================================
-- FORO Y CONSULTAS DE MISIÓN
-- ==========================================

-- Tablas para Preguntas del Foro
CREATE TABLE IF NOT EXISTS public.mission_forum_questions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    mission_id UUID NOT NULL REFERENCES public.missions(id) ON DELETE CASCADE,
    author_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    title TEXT NOT NULL CHECK (char_length(trim(title)) BETWEEN 5 AND 120),
    content TEXT NOT NULL CHECK (char_length(trim(content)) BETWEEN 10 AND 2000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_interaction_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_forum_questions_mission_interaction
ON public.mission_forum_questions (mission_id, last_interaction_at DESC);

ALTER TABLE public.mission_forum_questions ENABLE ROW LEVEL SECURITY;
GRANT SELECT, INSERT ON public.mission_forum_questions TO authenticated;

DROP POLICY IF EXISTS "Mission participants read forum questions" ON public.mission_forum_questions;
CREATE POLICY "Mission participants read forum questions"
ON public.mission_forum_questions
FOR SELECT TO authenticated
USING (
    EXISTS (
        SELECT 1
        FROM public.missions m
        WHERE m.id = mission_forum_questions.mission_id
          AND m.publisher_id = auth.uid()
    )
    OR EXISTS (
        SELECT 1
        FROM public.applications a
        WHERE a.mission_id = mission_forum_questions.mission_id
          AND a.solver_id = auth.uid()
          AND a.status IN ('Postulado', 'Aceptado')
    )
);

DROP POLICY IF EXISTS "Mission participants create forum questions" ON public.mission_forum_questions;
CREATE POLICY "Mission participants create forum questions"
ON public.mission_forum_questions
FOR INSERT TO authenticated
WITH CHECK (
    author_id = auth.uid()
    AND (
        EXISTS (
            SELECT 1
            FROM public.missions m
            WHERE m.id = mission_forum_questions.mission_id
              AND m.publisher_id = auth.uid()
        )
        OR EXISTS (
            SELECT 1
            FROM public.applications a
            WHERE a.mission_id = mission_forum_questions.mission_id
              AND a.solver_id = auth.uid()
              AND a.status IN ('Postulado', 'Aceptado')
        )
    )
);

-- Tablas para Respuestas del Foro
CREATE TABLE IF NOT EXISTS public.mission_forum_replies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id UUID NOT NULL
        REFERENCES public.mission_forum_questions(id) ON DELETE CASCADE,
    author_id UUID NOT NULL
        REFERENCES public.profiles(id) ON DELETE CASCADE,
    content TEXT NOT NULL
        CHECK (char_length(trim(content)) BETWEEN 1 AND 2000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_forum_replies_question_created
ON public.mission_forum_replies (question_id, created_at ASC);

ALTER TABLE public.mission_forum_replies ENABLE ROW LEVEL SECURITY;
GRANT SELECT, INSERT ON public.mission_forum_replies TO authenticated;

DROP POLICY IF EXISTS "Participants read forum replies" ON public.mission_forum_replies;
CREATE POLICY "Participants read forum replies"
ON public.mission_forum_replies
FOR SELECT TO authenticated
USING (
    EXISTS (
        SELECT 1
        FROM public.mission_forum_questions q
        WHERE q.id = mission_forum_replies.question_id
    )
);

DROP POLICY IF EXISTS "Participants create forum replies" ON public.mission_forum_replies;
CREATE POLICY "Participants create forum replies"
ON public.mission_forum_replies
FOR INSERT TO authenticated
WITH CHECK (
    author_id = auth.uid()
    AND EXISTS (
        SELECT 1
        FROM public.mission_forum_questions q
        WHERE q.id = mission_forum_replies.question_id
    )
);

CREATE OR REPLACE FUNCTION public.update_forum_question_interaction()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    UPDATE public.mission_forum_questions
    SET last_interaction_at = NEW.created_at
    WHERE id = NEW.question_id;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_forum_reply_interaction ON public.mission_forum_replies;
CREATE TRIGGER trg_forum_reply_interaction
AFTER INSERT ON public.mission_forum_replies
FOR EACH ROW
EXECUTE FUNCTION public.update_forum_question_interaction();

-- Tablas para Propuestas y Votaciones del Foro
CREATE TABLE IF NOT EXISTS public.mission_forum_proposals (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    mission_id UUID NOT NULL
        REFERENCES public.missions(id) ON DELETE CASCADE,
    author_id UUID NOT NULL
        REFERENCES public.profiles(id) ON DELETE CASCADE,
    title TEXT NOT NULL
        CHECK (char_length(trim(title)) BETWEEN 5 AND 120),
    description TEXT NOT NULL
        CHECK (char_length(trim(description)) BETWEEN 10 AND 1000),
    option_for TEXT NOT NULL
        CHECK (char_length(trim(option_for)) BETWEEN 1 AND 80),
    option_against TEXT NOT NULL
        CHECK (char_length(trim(option_against)) BETWEEN 1 AND 80),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.mission_forum_votes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    proposal_id UUID NOT NULL
        REFERENCES public.mission_forum_proposals(id) ON DELETE CASCADE,
    voter_id UUID NOT NULL
        REFERENCES public.profiles(id) ON DELETE CASCADE,
    vote_for BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT unique_vote_per_proposal UNIQUE (proposal_id, voter_id)
);

CREATE INDEX IF NOT EXISTS idx_forum_proposals_mission
ON public.mission_forum_proposals (mission_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_forum_votes_proposal
ON public.mission_forum_votes (proposal_id);

ALTER TABLE public.mission_forum_proposals ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.mission_forum_votes ENABLE ROW LEVEL SECURITY;

GRANT SELECT, INSERT ON public.mission_forum_proposals TO authenticated;
GRANT SELECT, INSERT ON public.mission_forum_votes TO authenticated;

DROP POLICY IF EXISTS "Participants read forum proposals" ON public.mission_forum_proposals;
CREATE POLICY "Participants read forum proposals"
ON public.mission_forum_proposals
FOR SELECT TO authenticated
USING (
    EXISTS (
        SELECT 1 FROM public.missions m
        WHERE m.id = mission_forum_proposals.mission_id
          AND m.publisher_id = auth.uid()
    )
    OR EXISTS (
        SELECT 1 FROM public.applications a
        WHERE a.mission_id = mission_forum_proposals.mission_id
          AND a.solver_id = auth.uid()
          AND a.status IN ('Postulado', 'Aceptado')
    )
);

DROP POLICY IF EXISTS "Publishers create forum proposals" ON public.mission_forum_proposals;
CREATE POLICY "Publishers create forum proposals"
ON public.mission_forum_proposals
FOR INSERT TO authenticated
WITH CHECK (
    author_id = auth.uid()
    AND EXISTS (
        SELECT 1 FROM public.missions m
        WHERE m.id = mission_forum_proposals.mission_id
          AND m.publisher_id = auth.uid()
    )
);

DROP POLICY IF EXISTS "Participants read forum votes" ON public.mission_forum_votes;
CREATE POLICY "Participants read forum votes"
ON public.mission_forum_votes
FOR SELECT TO authenticated
USING (
    EXISTS (
        SELECT 1
        FROM public.mission_forum_proposals p
        WHERE p.id = mission_forum_votes.proposal_id
    )
);

DROP POLICY IF EXISTS "Participants vote once" ON public.mission_forum_votes;
CREATE POLICY "Participants vote once"
ON public.mission_forum_votes
FOR INSERT TO authenticated
WITH CHECK (
    voter_id = auth.uid()
    AND EXISTS (
        SELECT 1
        FROM public.mission_forum_proposals p
        WHERE p.id = mission_forum_votes.proposal_id
          AND (
              EXISTS (
                  SELECT 1 FROM public.missions m
                  WHERE m.id = p.mission_id
                    AND m.publisher_id = auth.uid()
              )
              OR EXISTS (
                  SELECT 1 FROM public.applications a
                  WHERE a.mission_id = p.mission_id
                    AND a.solver_id = auth.uid()
                    AND a.status IN ('Postulado', 'Aceptado')
              )
          )
    )
);


NOTIFY pgrst, 'reload schema';

-- ============================================================
-- HU-102, 107, 112 y 113: apelaciones de cuenta
-- ============================================================
CREATE OR REPLACE FUNCTION public.get_account_appeals()
RETURNS TABLE (
    id UUID,
    user_id UUID,
    nickname TEXT,
    cause TEXT,
    reason TEXT,
    status TEXT,
    response TEXT,
    created_at TIMESTAMPTZ,
    reviewed_at TIMESTAMPTZ
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = auth.uid() AND p.role = 'moderator')
       OR NOT public.is_active_account() THEN
        RAISE EXCEPTION 'Solo un moderador activo puede ver las apelaciones.' USING ERRCODE = '42501';
    END IF;

    RETURN QUERY
    SELECT a.id,
           a.user_id,
           coalesce(nullif(btrim(p.nickname), ''), 'Usuario sin apodo')::TEXT,
           (SELECT s.reason::TEXT FROM public.moderation_sanctions s
             WHERE s.user_id = a.user_id AND s.sanction_type = 'Suspensión de cuenta' AND s.created_at <= a.created_at
             ORDER BY s.created_at DESC LIMIT 1),
           a.reason::TEXT,
           a.status::TEXT,
           a.response::TEXT,
           a.created_at,
           a.reviewed_at
      FROM public.user_appeals a
      JOIN public.profiles p ON p.id = a.user_id
     WHERE NOT EXISTS (SELECT 1 FROM public.account_deactivations d WHERE d.user_id = a.user_id)
     ORDER BY a.created_at DESC;
END;
$$;
REVOKE ALL ON FUNCTION public.get_account_appeals() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_account_appeals() TO authenticated;

CREATE OR REPLACE FUNCTION public.resolve_account_appeal(p_appeal_id UUID, p_approve BOOLEAN, p_response TEXT DEFAULT NULL)
RETURNS TEXT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_user_id UUID;
    v_status TEXT;
    v_created TIMESTAMPTZ;
    v_suspended TIMESTAMPTZ;
    v_response TEXT := nullif(btrim(coalesce(p_response, '')), '');
BEGIN
    IF NOT EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = auth.uid() AND p.role = 'moderator')
       OR NOT public.is_active_account() THEN
        RAISE EXCEPTION 'Solo un moderador activo puede resolver apelaciones.' USING ERRCODE = '42501';
    END IF;
    IF p_approve IS NULL THEN
        RAISE EXCEPTION 'Debes indicar si apruebas o rechazas la apelación.' USING ERRCODE = '22023';
    END IF;
    IF NOT p_approve AND (v_response IS NULL OR char_length(v_response) NOT BETWEEN 10 AND 500) THEN
        RAISE EXCEPTION 'La respuesta debe contener entre 10 y 500 caracteres.' USING ERRCODE = '22023';
    END IF;

    SELECT a.user_id, a.status, a.created_at INTO v_user_id, v_status, v_created
      FROM public.user_appeals a WHERE a.id = p_appeal_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'No se encontró la apelación.' USING ERRCODE = 'P0002';
    END IF;
    IF v_status NOT IN ('Pendiente', 'En revisión') THEN
        RAISE EXCEPTION 'La apelación ya fue resuelta.' USING ERRCODE = '22023';
    END IF;

    SELECT s.suspended_at INTO v_suspended FROM public.account_suspensions s WHERE s.user_id = v_user_id FOR UPDATE;
    IF NOT FOUND OR v_created < v_suspended THEN
        RAISE EXCEPTION 'La apelación no corresponde a una suspensión vigente.' USING ERRCODE = '22023';
    END IF;
    IF EXISTS (SELECT 1 FROM public.account_deactivations d WHERE d.user_id = v_user_id) THEN
        RAISE EXCEPTION 'La cuenta está desactivada y no se puede reactivar.' USING ERRCODE = '22023';
    END IF;

    UPDATE public.user_appeals
       SET status = CASE WHEN p_approve THEN 'Aceptada' ELSE 'Rechazada' END,
           response = v_response,
           reviewer_id = auth.uid(),
           reviewed_at = timezone('utc'::text, now())
     WHERE id = p_appeal_id;

    IF p_approve THEN
        DELETE FROM public.account_suspensions WHERE user_id = v_user_id;
        UPDATE public.moderation_sanctions SET status = 'Revocada'
         WHERE user_id = v_user_id AND sanction_type = 'Suspensión de cuenta' AND status = 'Activa';
        INSERT INTO public.user_notifications (user_id, title, message)
        VALUES (v_user_id, 'Tu cuenta fue reactivada', 'El equipo de moderación aprobó tu apelación.');
        RETURN 'Aceptada';
    END IF;

    INSERT INTO public.user_notifications (user_id, title, message)
    VALUES (v_user_id, 'Tu apelación fue rechazada', v_response);
    RETURN 'Rechazada';
END;
$$;
REVOKE ALL ON FUNCTION public.resolve_account_appeal(UUID, BOOLEAN, TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.resolve_account_appeal(UUID, BOOLEAN, TEXT) TO authenticated;

CREATE OR REPLACE FUNCTION public.get_my_account_appeal()
RETURNS TABLE (status TEXT, reason TEXT, response TEXT, created_at TIMESTAMPTZ, reviewed_at TIMESTAMPTZ)
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
    SELECT a.status::TEXT, a.reason::TEXT, a.response::TEXT, a.created_at, a.reviewed_at
      FROM public.user_appeals a
      JOIN public.account_suspensions s ON s.user_id = a.user_id
     WHERE a.user_id = auth.uid() AND a.created_at >= s.suspended_at
     ORDER BY a.created_at DESC
     LIMIT 1;
$$;
REVOKE ALL ON FUNCTION public.get_my_account_appeal() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_my_account_appeal() TO authenticated;

CREATE OR REPLACE FUNCTION public.submit_account_appeal(p_reason TEXT)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_reason TEXT := btrim(coalesce(p_reason, ''));
    v_suspended TIMESTAMPTZ;
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Debes iniciar sesión para apelar.' USING ERRCODE = '42501';
    END IF;
    IF char_length(v_reason) NOT BETWEEN 10 AND 2000 THEN
        RAISE EXCEPTION 'La apelación debe contener entre 10 y 2.000 caracteres.' USING ERRCODE = '22023';
    END IF;
    SELECT s.suspended_at INTO v_suspended FROM public.account_suspensions s WHERE s.user_id = auth.uid() FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Solo una cuenta suspendida puede presentar esta apelación.' USING ERRCODE = '42501';
    END IF;
    IF EXISTS (
        SELECT 1 FROM public.user_appeals
         WHERE user_id = auth.uid() AND status IN ('Pendiente', 'En revisión') AND created_at >= v_suspended
    ) THEN
        RAISE EXCEPTION 'Ya existe una apelación pendiente de revisión.' USING ERRCODE = '22023';
    END IF;
    IF EXISTS (
        SELECT 1 FROM public.user_appeals
         WHERE user_id = auth.uid() AND status = 'Rechazada' AND created_at >= v_suspended
    ) THEN
        RAISE EXCEPTION 'Tu apelación fue rechazada y la suspensión es definitiva.' USING ERRCODE = '22023';
    END IF;
    INSERT INTO public.user_appeals (user_id, reason) VALUES (auth.uid(), v_reason);
    RETURN TRUE;
END;
$$;
REVOKE ALL ON FUNCTION public.submit_account_appeal(TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.submit_account_appeal(TEXT) TO authenticated;
