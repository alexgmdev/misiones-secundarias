-- HU-071 | Reutiliza HU-067 y la bitácora existente. Ejecutar después del 01.
-- El cambio solo agrega una consulta propia y una condición de INSERT.
-- No modifica datos, permisos de tabla, políticas SELECT ni restricciones existentes.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
BEGIN
    IF to_regclass('public.mission_logbooks') IS NULL
       OR to_regclass('public.mission_participation_verifications') IS NULL
       OR to_regprocedure('public.verify_mission_participation(uuid,text)') IS NULL THEN
        RAISE EXCEPTION 'HU-071: se requieren la bitácora y la instalación de HU-067';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_class
        WHERE oid = 'public.mission_logbooks'::regclass AND relrowsecurity
    ) OR NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'public.mission_logbooks'::regclass
          AND conname = 'unique_mission_author'
          AND contype = 'u'
          AND convalidated
    ) THEN
        RAISE EXCEPTION 'HU-071: revisar RLS y la restricción única de autor y misión';
    END IF;

    -- El diseño se basa en inserciones. Si aparecen otros caminos de escritura
    -- en otro entorno, detenerse para revisar sin cambiar permisos ajenos.
    IF EXISTS (
        SELECT 1
        FROM (VALUES ('anon'), ('authenticated')) AS roles(rol)
        WHERE has_any_column_privilege(roles.rol, 'public.mission_logbooks', 'UPDATE')
           OR has_table_privilege(roles.rol, 'public.mission_logbooks', 'DELETE')
           OR has_table_privilege(roles.rol, 'public.mission_logbooks', 'TRUNCATE')
           OR has_table_privilege(roles.rol, 'public.mission_logbooks', 'TRIGGER')
    ) OR has_any_column_privilege('anon', 'public.mission_logbooks', 'INSERT')
      OR EXISTS (
          SELECT 1
          FROM pg_attribute AS a
          WHERE a.attrelid = 'public.mission_logbooks'::regclass
            AND a.attnum > 0 AND NOT a.attisdropped
            AND (
                NOT has_column_privilege('authenticated', a.attrelid, a.attnum, 'SELECT')
                OR (
                    a.attname IN ('mission_id', 'author_id', 'role', 'entry', 'participant_ids', 'participant_names')
                    AND NOT has_column_privilege('authenticated', a.attrelid, a.attnum, 'INSERT')
                )
            )
      ) THEN
        RAISE EXCEPTION 'HU-071: los permisos efectivos de la bitácora requieren revisión';
    END IF;

    IF current_user IN ('anon', 'authenticated')
       OR EXISTS (
           SELECT 1
           FROM pg_class AS c
           CROSS JOIN pg_roles AS r
           WHERE c.oid IN ('public.applications'::regclass,
                           'public.mission_participation_verifications'::regclass)
             AND r.rolname = current_user
             AND NOT (r.rolsuper OR r.rolbypassrls OR (c.relowner = r.oid AND NOT c.relforcerowsecurity))
       ) THEN
        RAISE EXCEPTION 'HU-071: ejecutar con el propietario autorizado de la función';
    END IF;

    IF to_regprocedure('public.has_mission_participation_verification(uuid)') IS NOT NULL
       OR EXISTS (
           SELECT 1 FROM pg_policies
           WHERE schemaname = 'public'
             AND tablename = 'mission_logbooks'
             AND policyname = 'hu071_require_verified_participation'
       ) THEN
        RAISE EXCEPTION 'HU-071: ya existe un objeto previsto; revisar con el script 03';
    END IF;
END;
$preflight$;

-- La identidad se deriva de la sesión. Devuelve únicamente el estado propio;
-- no devuelve códigos, datos de otra cuenta ni un identificador de acreditación.
CREATE FUNCTION public.has_mission_participation_verification(p_mission_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $eligibility$
    SELECT EXISTS (
        SELECT 1
        FROM public.applications AS a
        JOIN public.mission_participation_verifications AS v ON v.application_id = a.id
        WHERE a.mission_id = p_mission_id
          AND a.solver_id = auth.uid()
          AND a.status = 'Aceptado'
    );
$eligibility$;

COMMENT ON FUNCTION public.has_mission_participation_verification(uuid)
IS 'HU-071: consulta de acreditación propia por misión';

REVOKE ALL ON FUNCTION public.has_mission_participation_verification(uuid)
FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.has_mission_participation_verification(uuid)
TO authenticated;

-- RESTRICTIVE combina esta condición por AND con las políticas permisivas
-- existentes. Aplica también a un INSERT directo desde la API.
-- Para el publicador se mantiene la comprobación de su política existente.
CREATE POLICY hu071_require_verified_participation
ON public.mission_logbooks
AS RESTRICTIVE
FOR INSERT
TO authenticated
WITH CHECK (
    role = 'publicador'
    OR (
        role = 'participante'
        AND author_id = auth.uid()
        AND public.has_mission_participation_verification(mission_id)
    )
);

DO $permissions$
BEGIN
    IF has_function_privilege('anon', 'public.has_mission_participation_verification(uuid)', 'EXECUTE') THEN
        RAISE EXCEPTION 'HU-071: anon conserva permiso efectivo de ejecutar la función';
    END IF;
END;
$permissions$;

COMMIT;
