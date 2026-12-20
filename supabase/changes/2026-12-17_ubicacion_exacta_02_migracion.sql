-- HU-031 | 02 Migración. Preserva los datos exactos y protege el catálogo.
-- Ejecutar en el editor SQL después de revisar la verificación previa.
-- El bloqueo limita el tiempo de espera y evita escrituras durante el traspaso.
-- La segunda ejecución se detiene antes de copiar para evitar recapturar proyecciones.
BEGIN;
SET LOCAL lock_timeout = '5s';
LOCK TABLE public.missions IN SHARE ROW EXCLUSIVE MODE;

DO $check$
BEGIN
    IF to_regclass('public.mission_exact_locations') IS NOT NULL
       OR to_regprocedure('public.get_mission_exact_location(uuid)') IS NOT NULL
       OR to_regprocedure('public.hu031_owner_draft_location(uuid)') IS NOT NULL
       OR to_regprocedure('public.hu031_project_location_change()') IS NOT NULL
    THEN
        RAISE EXCEPTION 'HU-031: ya existen objetos de la migración. Revisar con el script 03';
    END IF;
    IF to_regprocedure('public.is_active_account()') IS NULL
       OR to_regprocedure('extensions.st_astext(extensions.geometry)') IS NULL
       OR to_regprocedure('extensions.st_snaptogrid(extensions.geometry,double precision)') IS NULL
       OR to_regprocedure('extensions.st_asewkb(extensions.geometry)') IS NULL
       OR to_regprocedure('extensions.st_x(extensions.geometry)') IS NULL
       OR to_regprocedure('extensions.st_y(extensions.geometry)') IS NULL
    THEN
        RAISE EXCEPTION 'HU-031: faltan funciones de PostGIS o la comprobación de cuenta activa';
    END IF;

    -- Los eventos CDC podrían incluir la escritura original antes de proyectarla.
    IF EXISTS (
        SELECT 1 FROM pg_publication_tables
        WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'missions'
    ) THEN
        RAISE EXCEPTION 'HU-031: revisar la publicación Realtime de missions antes de continuar';
    END IF;

    -- HU-072 y HU-038 escuchan status. Un trigger existente que se active
    -- al escribir las columnas de ubicación requiere revisar su interacción.
    IF EXISTS (
        SELECT 1 FROM pg_trigger AS t
        WHERE t.tgrelid = 'public.missions'::regclass
          AND NOT t.tgisinternal
          AND t.tgenabled <> 'D'
          AND (t.tgtype::integer & 16) <> 0
          AND (
              t.tgattr::text = ''
              OR EXISTS (
                  SELECT 1 FROM pg_attribute AS a
                  WHERE a.attrelid = t.tgrelid AND a.attname IN ('location', 'meeting_point')
                    AND a.attnum = ANY(t.tgattr::smallint[])
              )
          )
    ) THEN
        RAISE EXCEPTION 'HU-031: revisar los triggers existentes sobre la ubicación de missions';
    END IF;
END;
$check$;

CREATE TABLE public.mission_exact_locations (
    mission_id uuid PRIMARY KEY REFERENCES public.missions(id) ON DELETE CASCADE,
    location extensions.geography(Point, 4326),
    meeting_point text
);

ALTER TABLE public.mission_exact_locations ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.mission_exact_locations FROM PUBLIC, anon, authenticated;

-- Guardar la fuente original antes de modificar las columnas que se leen
-- desde la API. Los valores nulos históricos se conservan.
INSERT INTO public.mission_exact_locations (mission_id, location, meeting_point)
SELECT id, location, meeting_point
FROM public.missions;

DO $verify_copy$
BEGIN
    IF EXISTS (
        SELECT 1 FROM public.missions AS m
        LEFT JOIN public.mission_exact_locations AS d ON d.mission_id = m.id
        WHERE d.mission_id IS NULL
           OR extensions.st_asewkb(d.location::extensions.geometry)
              IS DISTINCT FROM extensions.st_asewkb(m.location::extensions.geometry)
           OR d.meeting_point IS DISTINCT FROM m.meeting_point
    ) THEN
        RAISE EXCEPTION 'HU-031: la copia privada no coincide con los datos originales';
    END IF;
END;
$verify_copy$;

-- Conservar el punto aproximado para HU-027, filtros y mapa.
-- No se modifica la modalidad, el estado ni sus políticas.
UPDATE public.missions
SET location = extensions.st_snaptogrid(location::extensions.geometry, 0.01)::extensions.geography,
    meeting_point = NULL
WHERE location IS NOT NULL OR meeting_point IS NOT NULL;

-- Los triggers AFTER capturan únicamente escrituras aceptadas por PostgreSQL.
-- Las escrituras de la proyección vuelven a disparar el trigger de su columna.
-- Ese segundo paso se omite solo al coincidir con la proyección esperada.
CREATE FUNCTION public.hu031_project_location_change()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $trigger$
DECLARE
    projected extensions.geography(Point, 4326);
BEGIN
    IF TG_OP = 'INSERT' THEN
        INSERT INTO public.mission_exact_locations (mission_id, location, meeting_point)
        VALUES (NEW.id, NEW.location, NEW.meeting_point);

        projected := extensions.st_snaptogrid(NEW.location::extensions.geometry, 0.01)::extensions.geography;
        UPDATE public.missions
        SET location = projected, meeting_point = NULL
        WHERE id = NEW.id
          AND (extensions.st_asewkb(NEW.location::extensions.geometry)
               IS DISTINCT FROM extensions.st_asewkb(projected::extensions.geometry)
               OR NEW.meeting_point IS NOT NULL);
    ELSIF TG_ARGV[0] = 'location' THEN
        IF pg_trigger_depth() > 1 AND EXISTS (
            SELECT 1 FROM public.mission_exact_locations AS d
            WHERE d.mission_id = NEW.id
              AND extensions.st_asewkb(OLD.location::extensions.geometry)
                  IS NOT DISTINCT FROM extensions.st_asewkb(d.location::extensions.geometry)
              AND extensions.st_asewkb(NEW.location::extensions.geometry)
                  IS NOT DISTINCT FROM extensions.st_asewkb(
                      extensions.st_snaptogrid(d.location::extensions.geometry, 0.01)
                  )
        ) THEN
            RETURN NULL;
        END IF;

        INSERT INTO public.mission_exact_locations (mission_id, location)
        VALUES (NEW.id, NEW.location)
        ON CONFLICT (mission_id) DO UPDATE SET location = EXCLUDED.location;

        projected := extensions.st_snaptogrid(NEW.location::extensions.geometry, 0.01)::extensions.geography;
        UPDATE public.missions SET location = projected
        WHERE id = NEW.id
          AND extensions.st_asewkb(NEW.location::extensions.geometry)
              IS DISTINCT FROM extensions.st_asewkb(projected::extensions.geometry);
    ELSIF TG_ARGV[0] = 'meeting_point' THEN
        IF pg_trigger_depth() > 1 AND NEW.meeting_point IS NULL AND EXISTS (
            SELECT 1 FROM public.mission_exact_locations AS d
            WHERE d.mission_id = NEW.id AND d.meeting_point IS NOT DISTINCT FROM OLD.meeting_point
        ) THEN
            RETURN NULL;
        END IF;

        INSERT INTO public.mission_exact_locations (mission_id, meeting_point)
        VALUES (NEW.id, NEW.meeting_point)
        ON CONFLICT (mission_id) DO UPDATE SET meeting_point = EXCLUDED.meeting_point;

        UPDATE public.missions SET meeting_point = NULL
        WHERE id = NEW.id AND NEW.meeting_point IS NOT NULL;
    ELSE
        RAISE EXCEPTION 'HU-031: trigger de ubicación mal configurado';
    END IF;
    RETURN NULL;
END;
$trigger$;

REVOKE ALL ON FUNCTION public.hu031_project_location_change() FROM PUBLIC, anon, authenticated;

CREATE TRIGGER hu031_capture_insert
AFTER INSERT ON public.missions
FOR EACH ROW EXECUTE FUNCTION public.hu031_project_location_change();

CREATE TRIGGER hu031_capture_location
AFTER UPDATE OF location ON public.missions
FOR EACH ROW EXECUTE FUNCTION public.hu031_project_location_change('location');

CREATE TRIGGER hu031_capture_meeting_point
AFTER UPDATE OF meeting_point ON public.missions
FOR EACH ROW EXECUTE FUNCTION public.hu031_project_location_change('meeting_point');

-- Contrato de edición: la vista conserva el texto y las coordenadas del
-- borrador propio, ya que se usan al retomarlo y publicarlo.
CREATE FUNCTION public.hu031_owner_draft_location(p_mission_id uuid)
RETURNS TABLE (meeting_point text, location text)
LANGUAGE sql STABLE STRICT
SECURITY DEFINER
SET search_path = ''
AS $owner$
    SELECT d.meeting_point, extensions.st_astext(d.location::extensions.geometry)
    FROM public.mission_exact_locations AS d
    JOIN public.missions AS m ON m.id = d.mission_id
    WHERE m.id = p_mission_id
      AND m.status = 'Borrador'
      AND m.publisher_id = (SELECT auth.uid())
      AND (SELECT public.is_active_account());
$owner$;

REVOKE ALL ON FUNCTION public.hu031_owner_draft_location(uuid) FROM PUBLIC, anon, authenticated;
-- El contrato SECURITY INVOKER de la vista permanece disponible para ambos roles.
-- La comprobación interna da cero filas a anon y a quien no es el dueño del borrador.
GRANT EXECUTE ON FUNCTION public.hu031_owner_draft_location(uuid) TO anon, authenticated;

CREATE OR REPLACE VIEW public.public_missions
WITH (security_invoker = true) AS
SELECT m.id,
       m.publisher_id,
       m.title,
       m.description,
       m.category,
       m.requirements,
       draft.meeting_point,
       m.modality,
       m.date_time,
       m.max_participants,
       m.status,
       m.created_at,
       COALESCE(draft.location, extensions.st_astext(m.location::extensions.geometry)) AS location,
       m.reward,
       m.moderation_hidden,
       m.consensus_date,
       m.capacity_policy
FROM public.missions AS m
LEFT JOIN LATERAL public.hu031_owner_draft_location(
    CASE WHEN m.status = 'Borrador' AND m.publisher_id = (SELECT auth.uid()) THEN m.id END
) AS draft ON true
WHERE m.status <> 'Suspendida';

-- Contrato de lectura de HU-031. El actor es el solucionador aceptado.
-- Se conserva la visibilidad de la misión de la vista actual.
CREATE FUNCTION public.get_mission_exact_location(p_mission_id uuid)
RETURNS TABLE (meeting_point text, latitude double precision, longitude double precision)
LANGUAGE sql STABLE STRICT
SECURITY DEFINER
SET search_path = ''
AS $solver$
    SELECT d.meeting_point,
           extensions.st_y(d.location::extensions.geometry),
           extensions.st_x(d.location::extensions.geometry)
    FROM public.mission_exact_locations AS d
    JOIN public.missions AS m ON m.id = d.mission_id
    WHERE m.id = p_mission_id
      AND m.modality = 'campo'
      AND m.status NOT IN ('Borrador', 'Suspendida')
      AND NOT m.moderation_hidden
      AND d.location IS NOT NULL
      AND (SELECT public.is_active_account())
      AND EXISTS (
          SELECT 1 FROM public.applications AS a
          WHERE a.mission_id = m.id AND a.solver_id = (SELECT auth.uid()) AND a.status = 'Aceptado'
      );
$solver$;

REVOKE ALL ON FUNCTION public.get_mission_exact_location(uuid) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_mission_exact_location(uuid) TO authenticated;

NOTIFY pgrst, 'reload schema';
COMMIT;
