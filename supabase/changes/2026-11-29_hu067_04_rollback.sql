-- HU-067 | Reversión manual y condicionada. Solo con aprobación del equipo.
-- Si se emitió algún código o se guardó alguna acreditación, se detiene
-- antes de eliminar objetos. No altera los datos ni los permisos de HU-048.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $rollback$
DECLARE
    codes_table regclass := to_regclass('public.mission_completion_codes');
    verifications_table regclass := to_regclass('public.mission_participation_verifications');
BEGIN
    IF codes_table IS NULL AND verifications_table IS NULL
       AND to_regprocedure('public.issue_mission_completion_code(uuid)') IS NULL
       AND to_regprocedure('public.verify_mission_participation(uuid,text)') IS NULL THEN
        RETURN;
    END IF;

    IF codes_table IS NULL OR verifications_table IS NULL
       OR obj_description(codes_table, 'pg_class') IS DISTINCT FROM 'HU-067: códigos privados de cierre'
       OR obj_description(verifications_table, 'pg_class') IS DISTINCT FROM 'HU-067: acreditaciones de participación'
       OR to_regprocedure('public.issue_mission_completion_code(uuid)') IS NULL
       OR to_regprocedure('public.verify_mission_participation(uuid,text)') IS NULL THEN
        RAISE EXCEPTION 'HU-067: el estado instalado requiere revisión manual antes de revertir';
    END IF;

    LOCK TABLE public.mission_completion_codes, public.mission_participation_verifications
    IN ACCESS EXCLUSIVE MODE;

    IF EXISTS (SELECT 1 FROM public.mission_completion_codes)
       OR EXISTS (SELECT 1 FROM public.mission_participation_verifications) THEN
        RAISE EXCEPTION 'HU-067: existen códigos o acreditaciones; detener y acordar cómo conservarlos';
    END IF;

    -- Sin CASCADE: si hay consumidores nuevos, PostgreSQL detiene la reversión.
    DROP FUNCTION public.verify_mission_participation(uuid, text);
    DROP FUNCTION public.issue_mission_completion_code(uuid);
    DROP TABLE public.mission_participation_verifications;
    DROP TABLE public.mission_completion_codes;
END;
$rollback$;

COMMIT;
