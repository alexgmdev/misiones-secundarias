-- HU-073 | Reversión manual con aprobación.
-- Aborta si ya hay alertas registradas: borrar la tabla perdería esa historia de seguridad.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
BEGIN
    IF to_regclass('public.mission_panic_alerts') IS NOT NULL
       AND EXISTS (SELECT 1 FROM public.mission_panic_alerts) THEN
        RAISE EXCEPTION 'HU-073 rollback: mission_panic_alerts contiene alertas; no se elimina para no perder la historia';
    END IF;
END;
$preflight$;

DROP FUNCTION IF EXISTS public.get_open_panic_alerts();
DROP FUNCTION IF EXISTS public.send_panic_alert(UUID, DOUBLE PRECISION, DOUBLE PRECISION, REAL);
DROP TABLE IF EXISTS public.mission_panic_alerts;

NOTIFY pgrst, 'reload schema';

COMMIT;
