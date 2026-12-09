-- HU-096 | Reversión manual con aprobación. Retira únicamente la RPC de HU-096.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $rollback$
DECLARE
    metrics_function regprocedure := to_regprocedure('public.get_mission_category_distribution()');
BEGIN
    IF metrics_function IS NULL THEN
        RETURN;
    END IF;

    IF obj_description(metrics_function::oid, 'pg_proc')
       IS DISTINCT FROM 'HU-096: distribución global de misiones por categoría para moderación' THEN
        RAISE EXCEPTION 'HU-096: la rutina no tiene la identificación esperada; detener la reversión';
    END IF;

    DROP FUNCTION public.get_mission_category_distribution() RESTRICT;
END;
$rollback$;

COMMIT;
