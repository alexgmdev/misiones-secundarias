-- HU-072 | Instalar después de HU-071. No reconstruye fechas históricas.
-- El código Android mantiene las escrituras de estado de HU-050 y HU-064.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
BEGIN
    IF to_regclass('public.missions') IS NULL
       OR to_regprocedure('public.has_mission_participation_verification(uuid)') IS NULL THEN
        RAISE EXCEPTION 'HU-072: se requieren missions y la consulta de acreditación de HU-071';
    END IF;

    IF NOT has_function_privilege('authenticated', 'public.has_mission_participation_verification(uuid)', 'EXECUTE')
       OR has_function_privilege('anon', 'public.has_mission_participation_verification(uuid)', 'EXECUTE') THEN
        RAISE EXCEPTION 'HU-072: revisar los permisos de la consulta de acreditación de HU-071';
    END IF;

    IF current_user IN ('anon', 'authenticated')
       OR NOT has_table_privilege(current_user, 'public.missions', 'SELECT')
       OR NOT has_table_privilege(current_user, 'public.missions', 'TRIGGER')
       OR NOT has_function_privilege(current_user, 'public.has_mission_participation_verification(uuid)', 'EXECUTE') THEN
        RAISE EXCEPTION 'HU-072: ejecutar con el propietario autorizado del despliegue';
    END IF;

    IF to_regclass('public.mission_lifecycle_times') IS NOT NULL
       OR to_regprocedure('public.record_mission_lifecycle_times()') IS NOT NULL
       OR to_regprocedure('public.get_post_mission_summary(uuid)') IS NOT NULL
       OR EXISTS (
           SELECT 1 FROM pg_trigger
           WHERE tgrelid = 'public.missions'::regclass
             AND tgname = 'hu072_record_mission_lifecycle_times'
             AND NOT tgisinternal
       ) THEN
        RAISE EXCEPTION 'HU-072: existe un objeto previsto; consultar la verificación posterior';
    END IF;
END;
$preflight$;

-- Las marcas pueden faltar en una misión que ya estaba en curso al instalar.
-- La duración se calcula en la consulta. No se persiste un valor derivado.
CREATE TABLE public.mission_lifecycle_times (
    mission_id uuid PRIMARY KEY REFERENCES public.missions(id) ON DELETE CASCADE,
    started_at timestamptz,
    completed_at timestamptz,
    CONSTRAINT mission_lifecycle_at_least_one_time
        CHECK (started_at IS NOT NULL OR completed_at IS NOT NULL)
);

COMMENT ON TABLE public.mission_lifecycle_times
IS 'HU-072: marcas oficiales de inicio y cierre';

ALTER TABLE public.mission_lifecycle_times ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.mission_lifecycle_times FROM PUBLIC, anon, authenticated;

-- La escritura está vinculada a la transición real de estado y se deshace
-- si se revierte la actualización de la misión. Las marcas son de servidor.
CREATE FUNCTION public.record_mission_lifecycle_times()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $record$
BEGIN
    IF OLD.status IN ('Publicada', 'Asignada') AND NEW.status = 'En progreso' THEN
        INSERT INTO public.mission_lifecycle_times AS times (mission_id, started_at)
        VALUES (NEW.id, clock_timestamp())
        ON CONFLICT (mission_id) DO UPDATE SET started_at = EXCLUDED.started_at
        WHERE times.started_at IS NULL AND times.completed_at IS NULL;
    ELSIF OLD.status = 'En progreso' AND NEW.status = 'Completada' THEN
        INSERT INTO public.mission_lifecycle_times AS times (mission_id, completed_at)
        VALUES (NEW.id, clock_timestamp())
        ON CONFLICT (mission_id) DO UPDATE SET completed_at = EXCLUDED.completed_at
        WHERE times.completed_at IS NULL;
    END IF;

    RETURN NEW;
END;
$record$;

COMMENT ON FUNCTION public.record_mission_lifecycle_times()
IS 'HU-072: registra transiciones de inicio y cierre';

REVOKE ALL ON FUNCTION public.record_mission_lifecycle_times()
FROM PUBLIC, anon, authenticated;

CREATE TRIGGER hu072_record_mission_lifecycle_times
AFTER UPDATE OF status ON public.missions
FOR EACH ROW
WHEN (OLD.status IS DISTINCT FROM NEW.status)
EXECUTE FUNCTION public.record_mission_lifecycle_times();

-- Sin fila: misión no elegible o usuario sin acreditación para esa misión.
-- Con fila y duración NULL: el usuario tiene acceso, pero faltan marcas
-- válidas. Los segundos se derivan del intervalo entre instantes reales.
CREATE FUNCTION public.get_post_mission_summary(p_mission_id uuid)
RETURNS TABLE (mission_title text, duration_seconds bigint)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $summary$
    SELECT m.title,
           CASE
               WHEN times.completed_at >= times.started_at
               THEN floor(extract(epoch FROM times.completed_at - times.started_at))::bigint
           END
    FROM public.missions AS m
    LEFT JOIN public.mission_lifecycle_times AS times ON times.mission_id = m.id
    WHERE m.id = p_mission_id
      AND m.status = 'Completada'
      AND public.has_mission_participation_verification(m.id);
$summary$;

COMMENT ON FUNCTION public.get_post_mission_summary(uuid)
IS 'HU-072: resumen de misión completada para el participante acreditado';

REVOKE ALL ON FUNCTION public.get_post_mission_summary(uuid)
FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_post_mission_summary(uuid) TO authenticated;

-- Una concesión heredada fuera del contrato bloquea toda la migración.
DO $permissions$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM (VALUES ('anon'), ('authenticated')) AS roles(rol)
        WHERE has_any_column_privilege(roles.rol, 'public.mission_lifecycle_times', 'SELECT')
           OR has_any_column_privilege(roles.rol, 'public.mission_lifecycle_times', 'INSERT')
           OR has_any_column_privilege(roles.rol, 'public.mission_lifecycle_times', 'UPDATE')
           OR has_table_privilege(roles.rol, 'public.mission_lifecycle_times', 'DELETE')
           OR has_table_privilege(roles.rol, 'public.mission_lifecycle_times', 'TRUNCATE')
           OR has_table_privilege(roles.rol, 'public.mission_lifecycle_times', 'TRIGGER')
           OR has_function_privilege(roles.rol, 'public.record_mission_lifecycle_times()', 'EXECUTE')
    ) OR has_function_privilege('anon', 'public.get_post_mission_summary(uuid)', 'EXECUTE')
      OR NOT has_function_privilege('authenticated', 'public.get_post_mission_summary(uuid)', 'EXECUTE') THEN
        RAISE EXCEPTION 'HU-072: se encontraron permisos efectivos fuera del contrato';
    END IF;
END;
$permissions$;

COMMIT;
