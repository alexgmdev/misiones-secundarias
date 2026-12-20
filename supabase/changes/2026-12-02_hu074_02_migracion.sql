-- HU-074 | Abandonar misión. Ejecutar después del 01 (con listo_para_migrar = true).
-- Agrega: estado 'Abandonado' en applications.status (CHECK reconstruido con los 4 estados reales + 'Abandonado'),
-- tabla mission_abandonments (solo lectura para clientes) y RPC abandon_mission (SECURITY DEFINER).
-- No modifica columnas, grants ni el trigger enforce_application_client_write de applications.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
DECLARE
    v_def TEXT;
BEGIN
    IF to_regprocedure('public.is_active_account()') IS NULL
       OR to_regclass('public.user_notifications') IS NULL
       OR to_regclass('public.mission_surrender_requests') IS NULL THEN
        RAISE EXCEPTION 'HU-074: se requieren is_active_account(), user_notifications y mission_surrender_requests';
    END IF;

    IF to_regclass('public.mission_abandonments') IS NOT NULL
       OR to_regprocedure('public.abandon_mission(uuid)') IS NOT NULL THEN
        RAISE EXCEPTION 'HU-074: ya existe mission_abandonments o abandon_mission(uuid); revisar con el script 03';
    END IF;

    SELECT pg_get_constraintdef(c.oid) INTO v_def
    FROM pg_constraint AS c
    WHERE c.conrelid = 'public.applications'::regclass AND c.conname = 'applications_status_check';

    IF v_def IS NULL
       OR v_def NOT LIKE '%Postulado%' OR v_def NOT LIKE '%Aceptado%' OR v_def NOT LIKE '%Rechazado%'
       OR v_def NOT LIKE '%Cancelada por moderación%' OR v_def LIKE '%Abandonado%' THEN
        RAISE EXCEPTION 'HU-074: el CHECK applications_status_check no coincide con lo inspeccionado: %', v_def;
    END IF;
END;
$preflight$;

-- 1) CHECK reconstruido: los 4 estados reales + 'Abandonado'.
ALTER TABLE public.applications DROP CONSTRAINT IF EXISTS applications_status_check;
ALTER TABLE public.applications ADD CONSTRAINT applications_status_check
    CHECK (status = ANY (ARRAY['Postulado', 'Aceptado', 'Rechazado', 'Cancelada por moderación', 'Abandonado']));

-- 2) Registro de la hora del abandono; los clientes solo leen, las escrituras pasan por el RPC.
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

COMMIT;
