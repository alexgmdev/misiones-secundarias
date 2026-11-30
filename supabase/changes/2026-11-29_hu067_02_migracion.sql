-- HU-067 | Instalar después del correctivo de seguridad de applications (HU-048)
-- y de la verificación 01. No modifica missions, applications ni sus permisos.
-- No aplicar dos veces. El bloque de precondiciones detiene una reinstalación.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
BEGIN
    IF to_regclass('public.mission_completion_codes') IS NOT NULL
       OR to_regclass('public.mission_participation_verifications') IS NOT NULL
       OR to_regprocedure('public.issue_mission_completion_code(uuid)') IS NOT NULL
       OR to_regprocedure('public.verify_mission_participation(uuid,text)') IS NOT NULL THEN
        RAISE EXCEPTION 'HU-067: ya existe un objeto previsto; revisar con el script 03';
    END IF;

    IF to_regprocedure('pg_catalog.gen_random_uuid()') IS NULL THEN
        RAISE EXCEPTION 'HU-067: el motor no expone el generador aleatorio requerido';
    END IF;

    -- El propietario de las RPC debe poder verificar misiones y postulaciones bajo RLS.
    IF EXISTS (
        SELECT 1
        FROM pg_class AS c
        CROSS JOIN pg_roles AS r
        WHERE c.oid IN ('public.missions'::regclass, 'public.applications'::regclass)
          AND r.rolname = current_user
          AND NOT (r.rolsuper OR r.rolbypassrls OR (c.relowner = r.oid AND NOT c.relforcerowsecurity))
    ) OR current_user IN ('anon', 'authenticated') THEN
        RAISE EXCEPTION 'HU-067: ejecutar con el propietario autorizado de las RPC';
    END IF;

    IF NOT (
    SELECT EXISTS (
        SELECT 1
        FROM pg_class AS c
        JOIN pg_trigger AS t ON t.tgrelid = c.oid
        JOIN pg_proc AS p ON p.oid = t.tgfoid
        WHERE c.oid = 'public.applications'::regclass
          AND c.relrowsecurity
          AND t.tgname = 'enforce_application_client_write'
          AND t.tgenabled IN ('O', 'A')
          AND t.tgtype = 23 -- BEFORE INSERT OR UPDATE, FOR EACH ROW
          AND t.tgnargs = 0
          AND t.tgqual IS NULL
          AND t.tgattr::text = ''
          AND p.oid = to_regprocedure('public.enforce_application_client_write()')
          AND p.proowner = c.relowner
          AND NOT p.prosecdef
    )
    ) OR has_table_privilege('authenticated', 'public.applications', 'INSERT')
      OR has_table_privilege('authenticated', 'public.applications', 'UPDATE')
      OR EXISTS (
    SELECT 1
    FROM (VALUES ('anon'), ('authenticated')) AS r(rol)
    WHERE has_table_privilege(r.rol, 'public.applications', 'TRUNCATE')
       OR has_table_privilege(r.rol, 'public.applications', 'TRIGGER')
      ) OR EXISTS (
          SELECT 1
          FROM (
    SELECT a.attname AS columna,
           has_column_privilege('authenticated', a.attrelid, a.attnum, 'INSERT') AS insercion,
           has_column_privilege('authenticated', a.attrelid, a.attnum, 'UPDATE') AS actualizacion
    FROM pg_attribute AS a
    WHERE a.attrelid = 'public.applications'::regclass
      AND a.attnum > 0
      AND NOT a.attisdropped
          ) AS permisos
          WHERE insercion IS DISTINCT FROM (columna IN ('mission_id', 'solver_id'))
             OR actualizacion IS DISTINCT FROM (columna IN ('status', 'is_on_way', 'arrived_at'))
      ) THEN
        RAISE EXCEPTION 'HU-067: falta verificar el correctivo de seguridad de applications';
    END IF;
END;
$preflight$;

-- Un código por misión. Su valor debe poder recuperarse por el publicador.
-- El código se conserva en una relación sin acceso directo de clientes.
CREATE TABLE public.mission_completion_codes (
    mission_id uuid PRIMARY KEY REFERENCES public.missions(id) ON DELETE CASCADE,
    verification_code text NOT NULL UNIQUE
);
COMMENT ON TABLE public.mission_completion_codes IS 'HU-067: códigos privados de cierre';

-- La PK desduplica acreditaciones por postulación; la FK reutiliza la relación
-- con el solucionador y su misión. Las HU posteriores podrán consumir el registro.
CREATE TABLE public.mission_participation_verifications (
    application_id uuid PRIMARY KEY REFERENCES public.applications(id) ON DELETE CASCADE,
    verified_at timestamptz NOT NULL DEFAULT now()
);
COMMENT ON TABLE public.mission_participation_verifications IS 'HU-067: acreditaciones de participación';

ALTER TABLE public.mission_completion_codes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.mission_participation_verifications ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.mission_completion_codes, public.mission_participation_verifications
FROM PUBLIC, anon, authenticated;

-- La misión se bloquea antes de leer/crear el código. Emisiones simultáneas
-- devuelven el mismo valor. La pantalla actual pide el código antes de cerrar.
CREATE FUNCTION public.issue_mission_completion_code(p_mission_id uuid)
RETURNS text
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $issue$
DECLARE
    actor_id uuid := auth.uid();
    code_value text;
    random_value text;
BEGIN
    IF actor_id IS NULL THEN
        RAISE EXCEPTION 'Acción no autorizada' USING ERRCODE = '42501';
    END IF;

    PERFORM 1
    FROM public.missions AS m
    WHERE m.id = p_mission_id
      AND m.publisher_id = actor_id
      AND m.status IN ('En progreso', 'Completada')
    FOR NO KEY UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'No se puede obtener el código de esta misión' USING ERRCODE = '42501';
    END IF;

    SELECT c.verification_code INTO code_value
    FROM public.mission_completion_codes AS c
    WHERE c.mission_id = p_mission_id;

    IF FOUND THEN
        RETURN code_value;
    END IF;

    -- UUID aleatorio del servidor. Tomar 16 dígitos aleatorios y omitir
    -- las posiciones fijas de versión y variante. Conserva el prefijo CALI-.
    random_value := replace(pg_catalog.gen_random_uuid()::text, '-', '');
    code_value := 'CALI-' || upper(substr(random_value, 1, 12) || substr(random_value, 18, 4));

    INSERT INTO public.mission_completion_codes (mission_id, verification_code)
    VALUES (p_mission_id, code_value);

    RETURN code_value;
END;
$issue$;

-- TRUE significa acreditada, incluido un reintento con los mismos requisitos.
-- FALSE reúne los rechazos para no revelar el código ni el motivo de elegibilidad.
CREATE FUNCTION public.verify_mission_participation(p_mission_id uuid, p_code text)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $verify$
DECLARE
    actor_id uuid := auth.uid();
    target_application_id uuid;
BEGIN
    IF actor_id IS NULL OR p_code IS NULL THEN
        RETURN false;
    END IF;

    -- Mismo orden de bloqueo que en la emisión: primero la misión.
    PERFORM 1
    FROM public.missions AS m
    WHERE m.id = p_mission_id AND m.status = 'Completada'
    FOR SHARE;

    IF NOT FOUND THEN
        RETURN false;
    END IF;

    SELECT a.id INTO target_application_id
    FROM public.applications AS a
    WHERE a.mission_id = p_mission_id
      AND a.solver_id = actor_id
      AND a.status = 'Aceptado'
    FOR SHARE;

    IF NOT FOUND OR NOT EXISTS (
        SELECT 1
        FROM public.mission_completion_codes AS c
        WHERE c.mission_id = p_mission_id AND c.verification_code = p_code
    ) THEN
        RETURN false;
    END IF;

    INSERT INTO public.mission_participation_verifications (application_id)
    VALUES (target_application_id)
    ON CONFLICT (application_id) DO NOTHING;

    RETURN true;
END;
$verify$;

REVOKE ALL ON FUNCTION public.issue_mission_completion_code(uuid)
FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.verify_mission_participation(uuid, text)
FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.issue_mission_completion_code(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.verify_mission_participation(uuid, text) TO authenticated;

-- Fallar si una concesión heredada permite acceso directo a algún rol cliente.
DO $permissions$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM (VALUES ('anon'), ('authenticated')) AS r(rol)
        CROSS JOIN (VALUES
            ('public.mission_completion_codes'),
            ('public.mission_participation_verifications')
        ) AS t(tabla)
        WHERE has_any_column_privilege(r.rol, t.tabla, 'SELECT')
           OR has_any_column_privilege(r.rol, t.tabla, 'INSERT')
           OR has_any_column_privilege(r.rol, t.tabla, 'UPDATE')
           OR has_table_privilege(r.rol, t.tabla, 'DELETE')
           OR has_table_privilege(r.rol, t.tabla, 'TRUNCATE')
           OR has_table_privilege(r.rol, t.tabla, 'TRIGGER')
    ) OR has_function_privilege('anon', 'public.issue_mission_completion_code(uuid)', 'EXECUTE')
      OR has_function_privilege('anon', 'public.verify_mission_participation(uuid,text)', 'EXECUTE') THEN
        RAISE EXCEPTION 'HU-067: se encontraron permisos efectivos de cliente fuera del contrato';
    END IF;
END;
$permissions$;

COMMIT;
