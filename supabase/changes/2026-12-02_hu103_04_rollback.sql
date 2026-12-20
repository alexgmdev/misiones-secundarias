-- HU-103 | Reversión manual con aprobación. No toca moderation_reports ni sus datos.
-- Tras revertir, la pantalla "Mis reportes" mostrará un error hasta reaplicar el 02.
BEGIN;
SET LOCAL lock_timeout = '5s';

DROP FUNCTION IF EXISTS public.get_my_reports();

NOTIFY pgrst, 'reload schema';

COMMIT;
