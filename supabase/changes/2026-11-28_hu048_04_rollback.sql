-- HU-048 | Reversión manual. Aplicar solo con autorización del equipo.
-- Retira exclusivamente las dos funciones y el registro de HU-048.
-- Si existen ratificaciones, se detiene para preservar los datos.
BEGIN;

DO $$
DECLARE
    registro regclass := to_regclass('public.mission_arrival_confirmations');
BEGIN
    IF registro IS NULL THEN
        IF to_regprocedure('public.get_pending_arrival_confirmations(uuid)') IS NOT NULL
            OR to_regprocedure('public.confirm_arrival(uuid,uuid)') IS NOT NULL THEN
            RAISE EXCEPTION 'HU-048: quedan funciones sin registro identificado; revisar manualmente';
        END IF;
        RETURN;
    END IF;

    IF obj_description(registro, 'pg_class') IS DISTINCT FROM 'HU-048: ratificaciones de llegada' THEN
        RAISE EXCEPTION 'HU-048: el registro no está identificado como parte de esta migración';
    END IF;

    -- Impide que se inserte una ratificación después de comprobar que está vacío.
    LOCK TABLE public.mission_arrival_confirmations IN ACCESS EXCLUSIVE MODE;
    IF EXISTS (SELECT 1 FROM public.mission_arrival_confirmations) THEN
        RAISE EXCEPTION 'HU-048: hay ratificaciones registradas; detener y acordar cómo conservarlas';
    END IF;

    -- Sin CASCADE: las dependencias externas detienen el rollback.
    DROP FUNCTION IF EXISTS public.confirm_arrival(uuid, uuid);
    DROP FUNCTION IF EXISTS public.get_pending_arrival_confirmations(uuid);
    DROP TABLE public.mission_arrival_confirmations;
END;
$$;

COMMIT;
-- Resultado esperado: desaparecen los objetos de HU-048 y se conserva applications.
-- Si ya se revirtió, el bloque termina sin cambios.
