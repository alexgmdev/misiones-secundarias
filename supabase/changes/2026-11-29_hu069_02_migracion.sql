-- HU-069 | Instalar después de HU-068 y del script 01.
-- Guarda el descargo y confirma su recepción. No modifica el strike,
-- no envía reportes a moderación y no añade estados de resolución.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_class
        WHERE oid = to_regclass('public.mission_lateness_strikes') AND relrowsecurity
    ) THEN
        RAISE EXCEPTION 'HU-069: se requiere el registro de HU-068 con RLS activo';
    END IF;

    IF NOT has_table_privilege('authenticated', 'public.mission_lateness_strikes', 'SELECT')
       OR has_any_column_privilege('anon', 'public.mission_lateness_strikes', 'SELECT')
       OR EXISTS (
           SELECT 1 FROM (VALUES ('anon'), ('authenticated')) AS roles(rol)
           WHERE has_any_column_privilege(roles.rol, 'public.mission_lateness_strikes', 'INSERT')
              OR has_any_column_privilege(roles.rol, 'public.mission_lateness_strikes', 'UPDATE')
              OR has_table_privilege(roles.rol, 'public.mission_lateness_strikes', 'DELETE')
              OR has_table_privilege(roles.rol, 'public.mission_lateness_strikes', 'TRUNCATE')
              OR has_table_privilege(roles.rol, 'public.mission_lateness_strikes', 'TRIGGER')
       ) THEN
        RAISE EXCEPTION 'HU-069: los permisos efectivos de HU-068 requieren revisión';
    END IF;

    IF current_user IN ('anon', 'authenticated') OR EXISTS (
        SELECT 1
        FROM pg_class AS c
        CROSS JOIN pg_roles AS r
        WHERE c.oid = 'public.mission_lateness_strikes'::regclass
          AND r.rolname = current_user
          AND NOT (r.rolsuper OR r.rolbypassrls OR (c.relowner = r.oid AND NOT c.relforcerowsecurity))
    ) THEN
        RAISE EXCEPTION 'HU-069: ejecutar con el propietario autorizado de la función';
    END IF;

    IF to_regclass('public.mission_strike_appeals') IS NOT NULL
       OR to_regprocedure('public.submit_mission_strike_appeal(uuid,text)') IS NOT NULL THEN
        RAISE EXCEPTION 'HU-069: ya existe un objeto previsto; revisar con el script 03';
    END IF;
END;
$preflight$;

-- La PK es también la FK: hay un solo descargo por strike y su autor
-- se obtiene de la sanción. Se conservan las reglas de borrado de HU-068.
CREATE TABLE public.mission_strike_appeals (
    strike_id uuid PRIMARY KEY REFERENCES public.mission_lateness_strikes(id) ON DELETE CASCADE,
    justification text NOT NULL CHECK (justification ~ '[^[:space:]]'),
    submitted_at timestamptz NOT NULL DEFAULT clock_timestamp()
);

COMMENT ON TABLE public.mission_strike_appeals
IS 'HU-069: descargos de strikes por tardanza';

ALTER TABLE public.mission_strike_appeals ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.mission_strike_appeals FROM PUBLIC, anon, authenticated;
GRANT SELECT ON TABLE public.mission_strike_appeals TO authenticated;

-- La lectura del strike en HU-068 también permite al publicador. En esta
-- relación se exige ser el solucionador afectado para leer el descargo.
CREATE POLICY hu069_read_own_strike_appeals
ON public.mission_strike_appeals
FOR SELECT TO authenticated
USING (
    EXISTS (
        SELECT 1 FROM public.mission_lateness_strikes AS s
        WHERE s.id = mission_strike_appeals.strike_id
          AND s.solver_id = auth.uid()
    )
);

-- TRUE confirma recepción, incluido un reintento válido. No reemplaza el
-- texto ni la fecha originales. FALSE no revela si existe un strike ajeno.
CREATE FUNCTION public.submit_mission_strike_appeal(p_strike_id uuid, p_justification text)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $appeal$
DECLARE
    actor_id uuid := auth.uid();
    normalized_text text := btrim(p_justification);
BEGIN
    IF actor_id IS NULL OR normalized_text IS NULL OR normalized_text !~ '[^[:space:]]' THEN
        RETURN false;
    END IF;

    -- Mantener estable el vínculo con el solucionador mientras se registra.
    PERFORM 1 FROM public.mission_lateness_strikes AS s
    WHERE s.id = p_strike_id AND s.solver_id = actor_id
    FOR SHARE;

    IF NOT FOUND THEN
        RETURN false;
    END IF;

    INSERT INTO public.mission_strike_appeals (strike_id, justification)
    VALUES (p_strike_id, normalized_text)
    ON CONFLICT (strike_id) DO NOTHING;

    RETURN true;
END;
$appeal$;

COMMENT ON FUNCTION public.submit_mission_strike_appeal(uuid, text)
IS 'HU-069: envío de descargo por el solucionador sancionado';

REVOKE ALL ON FUNCTION public.submit_mission_strike_appeal(uuid, text)
FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.submit_mission_strike_appeal(uuid, text)
TO authenticated;

-- Una concesión heredada que permita escribir directamente también aborta.
DO $permissions$
BEGIN
    IF has_any_column_privilege('anon', 'public.mission_strike_appeals', 'SELECT')
       OR NOT has_table_privilege('authenticated', 'public.mission_strike_appeals', 'SELECT')
       OR has_function_privilege('anon', 'public.submit_mission_strike_appeal(uuid,text)', 'EXECUTE')
       OR NOT has_function_privilege('authenticated', 'public.submit_mission_strike_appeal(uuid,text)', 'EXECUTE')
       OR EXISTS (
           SELECT 1 FROM (VALUES ('anon'), ('authenticated')) AS roles(rol)
           WHERE has_any_column_privilege(roles.rol, 'public.mission_strike_appeals', 'INSERT')
              OR has_any_column_privilege(roles.rol, 'public.mission_strike_appeals', 'UPDATE')
              OR has_table_privilege(roles.rol, 'public.mission_strike_appeals', 'DELETE')
              OR has_table_privilege(roles.rol, 'public.mission_strike_appeals', 'TRUNCATE')
              OR has_table_privilege(roles.rol, 'public.mission_strike_appeals', 'TRIGGER')
       ) THEN
        RAISE EXCEPTION 'HU-069: existen permisos de cliente fuera del contrato';
    END IF;
END;
$permissions$;

COMMIT;
