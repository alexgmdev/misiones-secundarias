BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
DECLARE
    applications_table regclass := 'public.applications'::regclass;
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_attribute
        WHERE attrelid = applications_table
          AND attname = 'arrived_at'
          AND atttypid = 'timestamptz'::regtype
          AND NOT attisdropped
    ) THEN
        RAISE EXCEPTION 'HU-048: falta applications.arrived_at de tipo timestamptz';
    END IF;

    -- Conservar una barrera explícita de autorización. El UPDATE(status)
    -- es necesario para el publicador y queda protegido por el trigger.
    IF NOT EXISTS (
        SELECT 1
        FROM pg_class AS c
        JOIN pg_trigger AS t ON t.tgrelid = c.oid
        JOIN pg_proc AS p ON p.oid = t.tgfoid
        WHERE c.oid = applications_table
          AND c.relrowsecurity
          AND t.tgname = 'enforce_application_client_write'
          AND t.tgenabled IN ('O', 'A')
          AND t.tgtype = 23
          AND t.tgnargs = 0
          AND t.tgqual IS NULL
          AND p.oid = to_regprocedure('public.enforce_application_client_write()')
          AND p.proowner = c.relowner
          AND NOT p.prosecdef
    ) OR has_table_privilege('authenticated', applications_table, 'UPDATE')
      OR has_table_privilege('authenticated', applications_table, 'INSERT')
      OR EXISTS (
          SELECT 1
          FROM (VALUES ('authenticated'), ('anon')) AS r(rol)
          WHERE has_table_privilege(r.rol, applications_table, 'TRUNCATE')
             OR has_table_privilege(r.rol, applications_table, 'TRIGGER')
      )
      OR EXISTS (
          SELECT 1
          FROM pg_attribute AS a
          WHERE a.attrelid = applications_table
            AND a.attnum > 0
            AND NOT a.attisdropped
            AND (
                has_column_privilege('authenticated', a.attrelid, a.attnum, 'INSERT')
                    IS DISTINCT FROM (a.attname IN ('mission_id', 'solver_id'))
                OR
                has_column_privilege('authenticated', a.attrelid, a.attnum, 'UPDATE')
                    IS DISTINCT FROM (a.attname IN ('status', 'is_on_way', 'arrived_at'))
            )
      ) THEN
        RAISE EXCEPTION 'HU-048: falta el correctivo verificado de applications o sus permisos no coinciden';
    END IF;

    IF to_regclass('public.mission_arrival_confirmations') IS NOT NULL
       OR to_regprocedure('public.get_pending_arrival_confirmations(uuid)') IS NOT NULL
       OR to_regprocedure('public.confirm_arrival(uuid,uuid)') IS NOT NULL THEN
        RAISE EXCEPTION 'HU-048: ya existe uno o más objetos previstos; ejecutar la verificación posterior';
    END IF;
END;
$preflight$;

-- Una sola ratificación por postulación. Se conservan las cascadas previstas.
CREATE TABLE public.mission_arrival_confirmations (
    application_id uuid PRIMARY KEY
        REFERENCES public.applications(id) ON DELETE CASCADE,
    confirmed_by_application_id uuid NOT NULL
        REFERENCES public.applications(id) ON DELETE CASCADE,
    confirmed_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT distinct_arrival_participants
        CHECK (application_id <> confirmed_by_application_id)
);

COMMENT ON TABLE public.mission_arrival_confirmations
IS 'HU-048: ratificaciones de llegada';

CREATE INDEX ON public.mission_arrival_confirmations (confirmed_by_application_id);
ALTER TABLE public.mission_arrival_confirmations ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.mission_arrival_confirmations
FROM PUBLIC, anon, authenticated;

-- Solo devuelve datos de presentación para compañeros elegibles.
CREATE FUNCTION public.get_pending_arrival_confirmations(p_mission_id uuid)
RETURNS TABLE (application_id uuid, participant_name text)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $pending$
    SELECT target.id, profile.full_name
    FROM public.applications AS target
    JOIN public.profiles AS profile ON profile.id = target.solver_id
    WHERE target.mission_id = p_mission_id
      AND target.status = 'Aceptado'
      AND target.arrived_at IS NOT NULL
      AND target.solver_id <> auth.uid()
      AND EXISTS (
          SELECT 1
          FROM public.applications AS caller
          WHERE caller.mission_id = p_mission_id
            AND caller.solver_id = auth.uid()
            AND caller.status = 'Aceptado'
            AND caller.arrived_at IS NOT NULL
      )
      AND NOT EXISTS (
          SELECT 1
          FROM public.mission_arrival_confirmations AS confirmation
          WHERE confirmation.application_id = target.id
      )
    ORDER BY target.arrived_at, target.id;
$pending$;

-- TRUE significa ratificada, incluido un reintento válido.
-- El registro original permanece intacto ante confirmaciones simultáneas.
CREATE FUNCTION public.confirm_arrival(p_mission_id uuid, p_application_id uuid)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $confirm$
DECLARE
    caller_id uuid := auth.uid();
    caller_application_id uuid;
    target_application_id uuid;
    candidate record;
BEGIN
    IF caller_id IS NULL THEN
        RETURN false;
    END IF;

    -- Orden estable de bloqueo para conservar la elegibilidad durante la escritura.
    FOR candidate IN
        SELECT a.id, a.solver_id
        FROM public.applications AS a
        WHERE a.mission_id = p_mission_id
          AND a.status = 'Aceptado'
          AND a.arrived_at IS NOT NULL
          AND (a.solver_id = caller_id OR a.id = p_application_id)
        ORDER BY a.id
        FOR SHARE
    LOOP
        IF candidate.solver_id = caller_id THEN
            caller_application_id := candidate.id;
        ELSIF candidate.id = p_application_id THEN
            target_application_id := candidate.id;
        END IF;
    END LOOP;

    IF caller_application_id IS NULL OR target_application_id IS NULL THEN
        RETURN false;
    END IF;

    INSERT INTO public.mission_arrival_confirmations (
        application_id, confirmed_by_application_id
    )
    VALUES (target_application_id, caller_application_id)
    ON CONFLICT (application_id) DO NOTHING;

    RETURN true;
END;
$confirm$;

REVOKE ALL ON FUNCTION public.get_pending_arrival_confirmations(uuid)
FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.confirm_arrival(uuid, uuid)
FROM PUBLIC, anon, authenticated;

GRANT EXECUTE ON FUNCTION public.get_pending_arrival_confirmations(uuid)
TO authenticated;
GRANT EXECUTE ON FUNCTION public.confirm_arrival(uuid, uuid)
TO authenticated;

COMMIT;