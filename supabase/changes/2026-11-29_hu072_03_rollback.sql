-- HU-072 | Rollback manual con aprobación. Conserva las marcas ya capturadas:
-- si existe cualquier fila, se detiene antes de eliminar objetos.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $rollback$
DECLARE
    times_table regclass := to_regclass('public.mission_lifecycle_times');
    record_function regprocedure := to_regprocedure('public.record_mission_lifecycle_times()');
    summary_function regprocedure := to_regprocedure('public.get_post_mission_summary(uuid)');
    trigger_exists boolean;
BEGIN
    SELECT EXISTS (
        SELECT 1 FROM pg_trigger
        WHERE tgrelid = 'public.missions'::regclass
          AND tgname = 'hu072_record_mission_lifecycle_times'
          AND NOT tgisinternal
    ) INTO trigger_exists;

    IF times_table IS NULL AND record_function IS NULL
       AND summary_function IS NULL AND NOT trigger_exists THEN
        RETURN;
    END IF;

    IF times_table IS NULL OR record_function IS NULL
       OR summary_function IS NULL OR NOT trigger_exists
       OR obj_description(times_table, 'pg_class') IS DISTINCT FROM 'HU-072: marcas oficiales de inicio y cierre'
       OR obj_description(record_function::oid, 'pg_proc') IS DISTINCT FROM 'HU-072: registra transiciones de inicio y cierre'
       OR obj_description(summary_function::oid, 'pg_proc') IS DISTINCT FROM 'HU-072: resumen de misión completada para el participante acreditado' THEN
        RAISE EXCEPTION 'HU-072: estado de instalación inesperado; revisar antes de revertir';
    END IF;

    -- Bloquear primero missions, en el mismo orden que el trigger. Evita
    -- nuevas marcas mientras se comprueba si el registro puede retirarse.
    LOCK TABLE public.missions IN SHARE ROW EXCLUSIVE MODE;
    LOCK TABLE public.mission_lifecycle_times IN ACCESS EXCLUSIVE MODE;

    IF EXISTS (SELECT 1 FROM public.mission_lifecycle_times) THEN
        RAISE EXCEPTION 'HU-072: ya hay marcas oficiales; detener y acordar cómo preservarlas';
    END IF;

    DROP TRIGGER hu072_record_mission_lifecycle_times ON public.missions;
    -- Sin CASCADE: las dependencias externas hacen fallar la transacción.
    DROP FUNCTION public.get_post_mission_summary(uuid);
    DROP FUNCTION public.record_mission_lifecycle_times();
    DROP TABLE public.mission_lifecycle_times;
END;
$rollback$;

COMMIT;
