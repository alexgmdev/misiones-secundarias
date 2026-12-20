-- HU-048 | Corrección incremental: el publicador propietario confirma llegadas.
-- Prerrequisitos: correctivo aprobado de seguridad sobre public.applications
-- (enforce_application_client_write y permisos limitados) y la instalación
-- anterior de HU-048 (2026-11-28_hu048_02_migracion.sql).
-- Para preparar otro entorno: verificar el correctivo de applications,
-- ejecutar 01, 02 y 03 de la instalación anterior si todavía falta,
-- y después aplicar este archivo una sola vez y verificar la autoría y las RPC.
-- No ejecutar los scripts de rollback como parte de esa secuencia.
-- Si el entorno ya tiene confirmed_by_publisher_id, verificar el estado instalado.
-- Esta migración no modifica ni reasigna las confirmaciones históricas.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
DECLARE
    registry regclass := to_regclass('public.mission_arrival_confirmations');
BEGIN
    IF registry IS NULL
       OR to_regprocedure('public.get_pending_arrival_confirmations(uuid)') IS NULL
       OR to_regprocedure('public.confirm_arrival(uuid,uuid)') IS NULL THEN
        RAISE EXCEPTION 'HU-048: se requiere la instalación anterior completa';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM pg_class
        WHERE oid = registry
          AND relrowsecurity
          AND pg_get_userbyid(relowner) = current_user
          AND obj_description(oid, 'pg_class') = 'HU-048: ratificaciones de llegada'
    ) THEN
        RAISE EXCEPTION 'HU-048: revisar identidad, propietario y RLS del registro';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM pg_attribute
        WHERE attrelid = registry
          AND attname = 'confirmed_by_publisher_id'
          AND NOT attisdropped
    ) THEN
        RAISE EXCEPTION 'HU-048: la corrección ya se aplicó o la columna requiere revisión';
    END IF;

    -- Preservar la barrera instalada sobre las escrituras de applications.
    IF NOT EXISTS (
        SELECT 1
        FROM pg_class AS c
        JOIN pg_trigger AS t ON t.tgrelid = c.oid
        JOIN pg_proc AS p ON p.oid = t.tgfoid
        WHERE c.oid = 'public.applications'::regclass
          AND c.relrowsecurity
          AND t.tgname = 'enforce_application_client_write'
          AND t.tgenabled IN ('O', 'A')
          AND t.tgtype = 23
          AND t.tgnargs = 0
          AND t.tgqual IS NULL
          AND p.oid = to_regprocedure('public.enforce_application_client_write()')
          AND p.proowner = c.relowner
          AND NOT p.prosecdef
    ) OR has_table_privilege('authenticated', 'public.applications', 'UPDATE')
      OR has_table_privilege('authenticated', 'public.applications', 'INSERT')
      OR EXISTS (
          SELECT 1
          FROM (VALUES ('anon'), ('authenticated')) AS roles(rol)
          WHERE has_table_privilege(rol, 'public.applications', 'TRUNCATE')
             OR has_table_privilege(rol, 'public.applications', 'TRIGGER')
      ) THEN
        RAISE EXCEPTION 'HU-048: el correctivo de seguridad de applications requiere revisión';
    END IF;
END;
$preflight$;

-- Las filas existentes conservan sus dos referencias a postulaciones.
-- Las nuevas tendrán autor publicador y la referencia anterior quedará NULL.
ALTER TABLE public.mission_arrival_confirmations
    ADD COLUMN confirmed_by_publisher_id uuid,
    ALTER COLUMN confirmed_by_application_id DROP NOT NULL,
    ADD CONSTRAINT arrival_confirmation_publisher_fkey
        FOREIGN KEY (confirmed_by_publisher_id)
        REFERENCES public.profiles (id)
        DEFERRABLE INITIALLY DEFERRED,
    ADD CONSTRAINT arrival_confirmation_exactly_one_author
        CHECK (
            (confirmed_by_application_id IS NOT NULL)
            <> (confirmed_by_publisher_id IS NOT NULL)
        );

CREATE INDEX mission_arrival_confirmations_publisher_idx
    ON public.mission_arrival_confirmations (confirmed_by_publisher_id);

CREATE OR REPLACE FUNCTION public.get_pending_arrival_confirmations(p_mission_id uuid)
RETURNS TABLE (application_id uuid, participant_name text)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $pending$
    SELECT a.id, p.full_name
    FROM public.missions AS m
    JOIN public.applications AS a ON a.mission_id = m.id
    JOIN public.profiles AS p ON p.id = a.solver_id
    WHERE m.id = p_mission_id
      AND m.publisher_id = auth.uid()
      AND a.status = 'Aceptado'
      AND a.arrived_at IS NOT NULL
      AND NOT EXISTS (
          SELECT 1
          FROM public.mission_arrival_confirmations AS c
          WHERE c.application_id = a.id
      )
    ORDER BY a.arrived_at, a.id;
$pending$;

CREATE OR REPLACE FUNCTION public.confirm_arrival(
    p_mission_id uuid,
    p_application_id uuid
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $confirm$
DECLARE
    actor_id uuid := auth.uid();
BEGIN
    IF actor_id IS NULL THEN
        RETURN false;
    END IF;

    -- Mantener estable la propiedad de la misión hasta guardar la ratificación.
    PERFORM 1
    FROM public.missions AS m
    WHERE m.id = p_mission_id
      AND m.publisher_id = actor_id
    FOR SHARE;

    IF NOT FOUND THEN
        RETURN false;
    END IF;

    PERFORM 1
    FROM public.applications AS a
    WHERE a.id = p_application_id
      AND a.mission_id = p_mission_id
      AND a.status = 'Aceptado'
      AND a.arrived_at IS NOT NULL
    FOR SHARE;

    IF NOT FOUND THEN
        RETURN false;
    END IF;

    -- Una ratificación histórica o concurrente conserva su autor y su fecha.
    INSERT INTO public.mission_arrival_confirmations (
        application_id, confirmed_by_publisher_id
    )
    VALUES (p_application_id, actor_id)
    ON CONFLICT (application_id) DO NOTHING;

    RETURN true;
END;
$confirm$;

-- Mantener el acceso existente exclusivamente por las funciones autenticadas.
REVOKE ALL ON FUNCTION public.get_pending_arrival_confirmations(uuid)
    FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.confirm_arrival(uuid, uuid)
    FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_pending_arrival_confirmations(uuid)
    TO authenticated;
GRANT EXECUTE ON FUNCTION public.confirm_arrival(uuid, uuid)
    TO authenticated;

COMMIT;
