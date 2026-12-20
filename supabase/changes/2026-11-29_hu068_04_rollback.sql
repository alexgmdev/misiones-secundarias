-- HU-068 | Reversión manual con aprobación. No elimina strikes registrados.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $rollback$
DECLARE
    strike_table regclass := to_regclass('public.mission_lateness_strikes');
    query_function regprocedure := to_regprocedure('public.get_mission_strike_candidates(uuid)');
    write_function regprocedure := to_regprocedure('public.assign_mission_lateness_strike(uuid,uuid,text)');
BEGIN
    IF strike_table IS NULL AND query_function IS NULL AND write_function IS NULL THEN
        RETURN;
    END IF;

    IF strike_table IS NULL OR query_function IS NULL OR write_function IS NULL
       OR obj_description(strike_table, 'pg_class') IS DISTINCT FROM 'HU-068: strikes manuales por tardanza'
       OR obj_description(query_function::oid, 'pg_proc') IS DISTINCT FROM 'HU-068: contexto de tardanza para el publicador'
       OR obj_description(write_function::oid, 'pg_proc') IS DISTINCT FROM 'HU-068: asignación manual de strike' THEN
        RAISE EXCEPTION 'HU-068: estado de instalación inesperado; revisar antes de revertir';
    END IF;

    LOCK TABLE public.mission_lateness_strikes IN ACCESS EXCLUSIVE MODE;

    IF EXISTS (SELECT 1 FROM public.mission_lateness_strikes) THEN
        RAISE EXCEPTION 'HU-068: existen strikes guardados; detener y conservar el historial';
    END IF;

    -- Sin CASCADE: si una HU posterior depende de estos objetos, detener.
    DROP FUNCTION public.assign_mission_lateness_strike(uuid, uuid, text);
    DROP FUNCTION public.get_mission_strike_candidates(uuid);
    DROP TABLE public.mission_lateness_strikes;
END;
$rollback$;

COMMIT;
