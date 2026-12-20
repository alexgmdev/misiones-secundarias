-- HU-012 | Desactivación lógica de cuenta. Ejecutar después del 01 (con listo_para_migrar = true).
-- Agrega: tabla account_deactivations (sin acceso de clientes), deactivate_account_internal (sin grant a clientes),
-- deactivate_my_account() y moderator_deactivate_account(), is_active_account() y get_my_account_status()
-- extendidas (compatibles con las anteriores: activa/suspendida se comportan igual) y la política
-- avatars_delete_own para borrar la foto propia del bucket.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
DECLARE
    v_src TEXT;
BEGIN
    SELECT regexp_replace(prosrc, '\s+', ' ', 'g') INTO v_src FROM pg_proc WHERE oid = to_regprocedure('public.is_active_account()');
    IF v_src IS NULL OR v_src NOT LIKE '%account_suspensions%' OR v_src LIKE '%account_deactivations%' THEN
        RAISE EXCEPTION 'HU-012: is_active_account() no coincide con la versión esperada; revisar con el script 01';
    END IF;
    SELECT regexp_replace(prosrc, '\s+', ' ', 'g') INTO v_src FROM pg_proc WHERE oid = to_regprocedure('public.get_my_account_status()');
    IF v_src IS NULL OR v_src NOT LIKE '%Suspendida%' OR v_src LIKE '%Desactivada%' THEN
        RAISE EXCEPTION 'HU-012: get_my_account_status() no coincide con la versión esperada; revisar con el script 01';
    END IF;
    IF to_regclass('public.account_deactivations') IS NOT NULL THEN
        RAISE EXCEPTION 'HU-012: ya existe account_deactivations; revisar con el script 03';
    END IF;
END;
$preflight$;

-- 1) Registro de desactivaciones. Los clientes no la leen ni escriben: el estado llega por get_my_account_status().
CREATE TABLE public.account_deactivations (
    user_id UUID PRIMARY KEY REFERENCES public.profiles(id) ON DELETE CASCADE,
    deactivated_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now()),
    deactivated_by UUID REFERENCES public.profiles(id) ON DELETE SET NULL, -- NULL = el propio usuario
    source_report_id UUID REFERENCES public.moderation_reports(id) ON DELETE SET NULL,
    reason TEXT
);
ALTER TABLE public.account_deactivations ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.account_deactivations FROM PUBLIC, anon, authenticated;

-- 2) is_active_account(): igual que antes y además sin desactivación.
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

-- 3) get_my_account_status(): 'Desactivada' tiene prioridad sobre 'Suspendida'.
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

NOTIFY pgrst, 'reload schema';

COMMIT;
