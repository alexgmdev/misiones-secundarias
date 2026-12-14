-- HU-097 | Reversión manual con aprobación. Retira únicamente su RPC.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $rollback$
DECLARE
    metrics_function regprocedure := to_regprocedure('public.get_operational_metrics_comparison(date,date)');
BEGIN
    IF metrics_function IS NULL THEN
        RETURN;
    END IF;

    IF obj_description(metrics_function::oid, 'pg_proc')
       IS DISTINCT FROM 'HU-097: comparación mensual de misiones creadas y perfiles registrados para moderación' THEN
        RAISE EXCEPTION 'HU-097: la rutina no tiene la identificación esperada; detener la reversión';
    END IF;

    DROP FUNCTION public.get_operational_metrics_comparison(date,date) RESTRICT;
END;
$rollback$;

COMMIT;
