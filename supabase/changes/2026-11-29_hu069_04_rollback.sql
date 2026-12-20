-- HU-069 | Reversión manual y condicionada. Solo con autorización.
-- Si hay descargos, se detiene antes de eliminar cualquier objeto.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $rollback$
DECLARE
    appeal_table regclass := to_regclass('public.mission_strike_appeals');
    submit_function regprocedure := to_regprocedure('public.submit_mission_strike_appeal(uuid,text)');
BEGIN
    IF appeal_table IS NULL AND submit_function IS NULL THEN
        RETURN;
    END IF;

    IF appeal_table IS NULL OR submit_function IS NULL
       OR obj_description(appeal_table, 'pg_class') IS DISTINCT FROM 'HU-069: descargos de strikes por tardanza'
       OR obj_description(submit_function::oid, 'pg_proc') IS DISTINCT FROM 'HU-069: envío de descargo por el solucionador sancionado' THEN
        RAISE EXCEPTION 'HU-069: estado de instalación inesperado; revisar antes de revertir';
    END IF;

    LOCK TABLE public.mission_strike_appeals IN ACCESS EXCLUSIVE MODE;
    IF EXISTS (SELECT 1 FROM public.mission_strike_appeals) THEN
        RAISE EXCEPTION 'HU-069: existen descargos guardados; detener y conservar el historial';
    END IF;

    -- Sin CASCADE. Si otro objeto depende de HU-069, se revierte la transacción.
    DROP FUNCTION public.submit_mission_strike_appeal(uuid, text);
    DROP TABLE public.mission_strike_appeals;
END;
$rollback$;

COMMIT;
