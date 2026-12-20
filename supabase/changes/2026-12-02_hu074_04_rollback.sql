-- HU-074 | Reversión manual con aprobación.
-- Aborta si ya hay postulaciones 'Abandonado' o filas en mission_abandonments: revertir las perdería
-- (o dejaría el CHECK incumplido). En ese caso decidir manualmente qué estado dar a esas postulaciones.
-- Restaura el CHECK original de 4 estados. No toca el trigger ni los grants de applications.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
BEGIN
    IF EXISTS (SELECT 1 FROM public.applications WHERE status = 'Abandonado') THEN
        RAISE EXCEPTION 'HU-074 rollback: existen postulaciones con estado Abandonado; resolverlas manualmente antes de revertir';
    END IF;

    IF to_regclass('public.mission_abandonments') IS NOT NULL
       AND EXISTS (SELECT 1 FROM public.mission_abandonments) THEN
        RAISE EXCEPTION 'HU-074 rollback: mission_abandonments contiene registros; no se elimina para no perder la historia';
    END IF;
END;
$preflight$;

DROP FUNCTION IF EXISTS public.abandon_mission(UUID);
DROP TABLE IF EXISTS public.mission_abandonments;

ALTER TABLE public.applications DROP CONSTRAINT IF EXISTS applications_status_check;
ALTER TABLE public.applications ADD CONSTRAINT applications_status_check
    CHECK (status = ANY (ARRAY['Postulado', 'Aceptado', 'Rechazado', 'Cancelada por moderación']));

NOTIFY pgrst, 'reload schema';

COMMIT;
