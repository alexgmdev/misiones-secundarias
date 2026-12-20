-- =============================================================================
-- Reversa de: 2026-12-02_mission_consensus_date.sql (HU-022)
--
-- REQUISITO: ejecutar primero 2026-12-02_mission_capacity_policy_rollback.sql.
--            Este script asume que public_missions ya no expone capacity_policy.
--
-- ADVERTENCIA: se pierde la marca "fecha por consensuar". Las misiones con
-- date_time NULL reciben la fecha/hora actual (now()) solo para poder restaurar
-- el NOT NULL; ese valor NO representa la fecha real acordada. Revisar esas
-- filas manualmente antes de continuar si existen.
--
-- Idempotente. Ejecución manual en el SQL editor de Supabase.
-- =============================================================================

BEGIN;

-- 1. Informar (no bloquear) cuántas misiones quedarían con fecha artificial.
SELECT count(*) AS misiones_sin_fecha
  FROM public.missions
 WHERE date_time IS NULL;

-- 2. Rellenar NULL para poder restaurar la restricción.
UPDATE public.missions
   SET date_time = timezone('utc'::text, now())
 WHERE date_time IS NULL;

-- 3. Quitar consensus_date de la vista (CREATE OR REPLACE no permite eliminar
--    columnas; se recrea y se restauran los grants).
DROP VIEW IF EXISTS public.public_missions;

CREATE VIEW public.public_missions
    WITH (security_invoker = true) AS
SELECT id,
       publisher_id,
       title,
       description,
       category,
       requirements,
       meeting_point,
       modality,
       date_time,
       max_participants,
       status,
       created_at,
       ST_AsText(ST_SnapToGrid(location::geometry, 0.01)) AS location,
       reward,
       moderation_hidden
FROM public.missions
WHERE status <> 'Suspendida';

GRANT SELECT ON public.public_missions TO anon, authenticated;

-- 4. Restaurar NOT NULL y eliminar la columna.
ALTER TABLE public.missions
    DROP CONSTRAINT IF EXISTS missions_date_by_consensus_check;

ALTER TABLE public.missions
    ALTER COLUMN date_time SET NOT NULL;

ALTER TABLE public.missions
    DROP COLUMN IF EXISTS consensus_date;

COMMIT;

-- Verificación: date_time NOT NULL y consensus_date ausente.
SELECT column_name, is_nullable
  FROM information_schema.columns
 WHERE table_schema = 'public'
   AND table_name = 'missions'
   AND column_name IN ('date_time', 'consensus_date');
