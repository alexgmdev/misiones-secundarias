-- HU-102, 107, 112 y 113 | Apelaciones de cuenta. Ejecutar después del 01 (con listo_para_migrar = true).
-- Agrega get_account_appeals(), resolve_account_appeal() y get_my_account_appeal(), y redefine
-- submit_account_appeal() para que un rechazo sea definitivo en la suspensión actual. No crea tablas ni cambia filas.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
BEGIN
    IF to_regclass('public.user_appeals') IS NULL OR to_regclass('public.account_deactivations') IS NULL THEN
        RAISE EXCEPTION 'Apelaciones: faltan las migraciones de suspensión (HU-111) o desactivación (HU-012)';
    END IF;
END;
$preflight$;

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

COMMIT;
