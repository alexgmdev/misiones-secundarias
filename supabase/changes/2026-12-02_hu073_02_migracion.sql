-- HU-073 | Botón de pánico. Ejecutar después del 01 (con listo_para_migrar = true).
-- Agrega la tabla mission_panic_alerts (los clientes solo leen: el dueño y los moderadores) y los RPC
-- send_panic_alert (participante en misión En progreso) y get_open_panic_alerts (solo moderadores).
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
BEGIN
    IF to_regprocedure('public.is_active_account()') IS NULL
       OR to_regclass('public.user_notifications') IS NULL
       OR to_regclass('public.applications') IS NULL THEN
        RAISE EXCEPTION 'HU-073: se requieren is_active_account(), user_notifications y applications';
    END IF;

    IF to_regclass('public.mission_panic_alerts') IS NOT NULL
       OR to_regprocedure('public.send_panic_alert(uuid,double precision,double precision,real)') IS NOT NULL
       OR to_regprocedure('public.get_open_panic_alerts()') IS NOT NULL THEN
        RAISE EXCEPTION 'HU-073: ya existen objetos de pánico; revisar con el script 03';
    END IF;
END;
$preflight$;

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

COMMIT;
