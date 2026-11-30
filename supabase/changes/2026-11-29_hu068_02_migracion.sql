-- HU-068 | Instalar después del correctivo de applications y de HU-072.
-- No agrega sanciones automáticas ni cambia las tablas de asistencia o moderación.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
BEGIN
    IF to_regclass('public.mission_lifecycle_times') IS NULL OR NOT EXISTS (
        SELECT 1 FROM pg_trigger AS t
        WHERE t.tgrelid = to_regclass('public.applications')
          AND t.tgname = 'enforce_application_client_write'
          AND t.tgenabled IN ('O', 'A')
          AND t.tgtype = 23
          AND t.tgqual IS NULL
          AND t.tgattr::text = ''
          AND t.tgfoid = to_regprocedure('public.enforce_application_client_write()')
    )
      OR NOT EXISTS (
          SELECT 1 FROM pg_attribute
          WHERE attrelid = 'public.applications'::regclass
            AND attname = 'arrived_at'
            AND atttypid = 'timestamptz'::regtype
            AND NOT attisdropped
      ) OR NOT EXISTS (
          SELECT 1 FROM pg_attribute
          WHERE attrelid = to_regclass('public.mission_lifecycle_times')
            AND attname = 'started_at'
            AND atttypid = 'timestamptz'::regtype
            AND NOT attisdropped
      ) THEN
        RAISE EXCEPTION 'HU-068: revisar el correctivo de applications y las marcas de HU-072';
    END IF;

    IF current_user IN ('anon', 'authenticated') OR EXISTS (
        SELECT 1 FROM pg_class AS c
        CROSS JOIN pg_roles AS r
        WHERE c.oid IN ('public.missions'::regclass,
                        'public.applications'::regclass,
                        'public.mission_lifecycle_times'::regclass)
          AND r.rolname = current_user
          AND NOT (r.rolsuper OR r.rolbypassrls OR (c.relowner = r.oid AND NOT c.relforcerowsecurity))
    ) THEN
        RAISE EXCEPTION 'HU-068: ejecutar con el propietario autorizado de las funciones';
    END IF;

    IF to_regclass('public.mission_lateness_strikes') IS NOT NULL
       OR to_regprocedure('public.get_mission_strike_candidates(uuid)') IS NOT NULL
       OR to_regprocedure('public.assign_mission_lateness_strike(uuid,uuid,text)') IS NOT NULL THEN
        RAISE EXCEPTION 'HU-068: ya existe un objeto previsto; revisar con el script 03';
    END IF;
END;
$preflight$;

-- Independiente de la fila de postulación para conservar el strike si se retira.
-- Los perfiles y la misión retienen sus relaciones de borrado en cascada.
CREATE TABLE public.mission_lateness_strikes (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    mission_id uuid NOT NULL REFERENCES public.missions(id) ON DELETE CASCADE,
    solver_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    assigned_by uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    reason text NOT NULL CHECK (reason ~ '[^[:space:]]'),
    assigned_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    mission_started_at timestamptz NOT NULL,
    declared_arrived_at timestamptz NOT NULL,
    CONSTRAINT unique_lateness_strike_per_mission_solver UNIQUE (mission_id, solver_id),
    CONSTRAINT strike_arrival_after_start CHECK (declared_arrived_at > mission_started_at)
);

COMMENT ON TABLE public.mission_lateness_strikes
IS 'HU-068: strikes manuales por tardanza';

CREATE INDEX ON public.mission_lateness_strikes (solver_id);
CREATE INDEX ON public.mission_lateness_strikes (assigned_by);

ALTER TABLE public.mission_lateness_strikes ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.mission_lateness_strikes FROM PUBLIC, anon, authenticated;
GRANT SELECT ON TABLE public.mission_lateness_strikes TO authenticated;

-- El participante podrá consultar sus sanciones para el flujo futuro de HU-069.
CREATE POLICY hu068_read_own_or_published_mission_strikes
ON public.mission_lateness_strikes
FOR SELECT TO authenticated
USING (
    solver_id = auth.uid()
    OR EXISTS (
        SELECT 1 FROM public.missions AS m
        WHERE m.id = mission_lateness_strikes.mission_id
          AND m.publisher_id = auth.uid()
    )
);

-- Datos de contexto para el publicador. NULL representa una marca ausente.
-- No devuelve postulaciones ajenas ni crea strikes por el solo hecho de consultar.
CREATE FUNCTION public.get_mission_strike_candidates(p_mission_id uuid)
RETURNS TABLE (
    application_id uuid,
    mission_started_at timestamptz,
    declared_arrived_at timestamptz,
    strike_id uuid,
    eligible boolean
)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $candidates$
    SELECT a.id, times.started_at, a.arrived_at, s.id,
           s.id IS NULL AND coalesce(a.arrived_at > times.started_at, false)
    FROM public.missions AS m
    JOIN public.applications AS a ON a.mission_id = m.id
    LEFT JOIN public.mission_lifecycle_times AS times ON times.mission_id = m.id
    LEFT JOIN public.mission_lateness_strikes AS s
        ON s.mission_id = m.id AND s.solver_id = a.solver_id
    WHERE m.id = p_mission_id
      AND m.publisher_id = auth.uid()
      AND m.status = 'Completada'
      AND a.status = 'Aceptado';
$candidates$;

CREATE FUNCTION public.assign_mission_lateness_strike(
    p_mission_id uuid,
    p_application_id uuid,
    p_reason text
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $assign$
DECLARE
    actor_id uuid := auth.uid();
    participant_id uuid;
    started_time timestamptz;
    arrival_time timestamptz;
    strike_id uuid;
    normalized_reason text := btrim(p_reason);
BEGIN
    IF actor_id IS NULL OR normalized_reason IS NULL OR normalized_reason !~ '[^[:space:]]' THEN
        RETURN NULL;
    END IF;

    -- El servidor deriva la identidad del publicador y del solucionador.
    PERFORM 1 FROM public.missions AS m
    WHERE m.id = p_mission_id
      AND m.publisher_id = actor_id
      AND m.status = 'Completada'
    FOR SHARE;

    IF NOT FOUND THEN
        RETURN NULL;
    END IF;

    SELECT a.solver_id, a.arrived_at INTO participant_id, arrival_time
    FROM public.applications AS a
    WHERE a.id = p_application_id
      AND a.mission_id = p_mission_id
      AND a.status = 'Aceptado'
    FOR SHARE;

    IF NOT FOUND THEN
        RETURN NULL;
    END IF;

    -- Un reintento conserva el ID, motivo, autor y evidencia originales.
    SELECT s.id INTO strike_id FROM public.mission_lateness_strikes AS s
    WHERE s.mission_id = p_mission_id AND s.solver_id = participant_id;

    IF FOUND THEN
        RETURN strike_id;
    END IF;

    SELECT times.started_at INTO started_time
    FROM public.mission_lifecycle_times AS times
    WHERE times.mission_id = p_mission_id
    FOR SHARE;

    -- Sin margen de tolerancia. Igual al inicio y marcas ausentes no califican.
    IF started_time IS NULL OR arrival_time IS NULL OR arrival_time <= started_time THEN
        RETURN NULL;
    END IF;

    INSERT INTO public.mission_lateness_strikes (
        mission_id, solver_id, assigned_by, reason,
        mission_started_at, declared_arrived_at
    )
    VALUES (p_mission_id, participant_id, actor_id, normalized_reason, started_time, arrival_time)
    ON CONFLICT (mission_id, solver_id) DO NOTHING
    RETURNING id INTO strike_id;

    IF strike_id IS NULL THEN
        SELECT s.id INTO strike_id FROM public.mission_lateness_strikes AS s
        WHERE s.mission_id = p_mission_id AND s.solver_id = participant_id;
    END IF;

    RETURN strike_id;
END;
$assign$;

COMMENT ON FUNCTION public.get_mission_strike_candidates(uuid)
IS 'HU-068: contexto de tardanza para el publicador';

COMMENT ON FUNCTION public.assign_mission_lateness_strike(uuid, uuid, text)
IS 'HU-068: asignación manual de strike';

REVOKE ALL ON FUNCTION public.get_mission_strike_candidates(uuid)
FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.assign_mission_lateness_strike(uuid, uuid, text)
FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_mission_strike_candidates(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.assign_mission_lateness_strike(uuid, uuid, text) TO authenticated;

DO $permissions$
BEGIN
    IF has_any_column_privilege('anon', 'public.mission_lateness_strikes', 'SELECT')
       OR NOT has_table_privilege('authenticated', 'public.mission_lateness_strikes', 'SELECT')
       OR has_function_privilege('anon', 'public.get_mission_strike_candidates(uuid)', 'EXECUTE')
       OR has_function_privilege('anon', 'public.assign_mission_lateness_strike(uuid,uuid,text)', 'EXECUTE')
       OR EXISTS (
           SELECT 1 FROM (VALUES ('anon'), ('authenticated')) AS roles(rol)
           WHERE has_any_column_privilege(roles.rol, 'public.mission_lateness_strikes', 'INSERT')
              OR has_any_column_privilege(roles.rol, 'public.mission_lateness_strikes', 'UPDATE')
              OR has_table_privilege(roles.rol, 'public.mission_lateness_strikes', 'DELETE')
              OR has_table_privilege(roles.rol, 'public.mission_lateness_strikes', 'TRUNCATE')
              OR has_table_privilege(roles.rol, 'public.mission_lateness_strikes', 'TRIGGER')
       ) THEN
        RAISE EXCEPTION 'HU-068: existen permisos de cliente fuera del contrato';
    END IF;
END;
$permissions$;

COMMIT;
