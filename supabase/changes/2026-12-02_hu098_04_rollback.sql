-- HU-098 | Reversión manual con aprobación. Conserva todos los reportes existentes.
-- Tras revertir, la app de HU-098/HU-099 no podrá enviar reportes hasta reaplicar el 02.
BEGIN;
SET LOCAL lock_timeout = '5s';

DROP FUNCTION IF EXISTS public.submit_moderation_report(text, uuid, text, text);
DROP INDEX IF EXISTS public.moderation_reports_open_unique;

NOTIFY pgrst, 'reload schema';

COMMIT;
