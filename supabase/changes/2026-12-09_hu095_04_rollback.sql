-- HU-095 | Reversión manual con aprobación. Retira únicamente la RPC.
-- No borra datos ni toca los objetos de HU-072. El gráfico dejará de consultar.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $rollback$
DECLARE
    metrics_function regprocedure := to_regprocedure('public.get_mission_activity_by_day(date)');
BEGIN
    IF metrics_function IS NULL THEN
        RETURN;
    END IF;

    IF obj_description(metrics_function::oid, 'pg_proc')
       IS DISTINCT FROM 'HU-095: series diarias de misiones creadas y completadas para moderación' THEN
        RAISE EXCEPTION 'HU-095: la rutina no tiene la identificación esperada; detener la reversión';
    END IF;

    DROP FUNCTION public.get_mission_activity_by_day(date) RESTRICT;
END;
$rollback$;

COMMIT;
