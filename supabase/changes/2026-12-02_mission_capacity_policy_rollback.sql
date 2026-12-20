-- =============================================================================
-- Reversa de: 2026-12-02_mission_capacity_policy.sql (HU-037)
--
-- Se ejecuta ANTES de 2026-12-02_mission_consensus_date_rollback.sql.
-- Asume que consensus_date sigue existiendo en missions y en la vista.
--
-- ADVERTENCIA: se pierde la política configurada por cada publicador. Tras la
-- reversa, el sistema vuelve al comportamiento único de cerrar postulaciones.
--
-- Idempotente. Ejecución manual en el SQL editor de Supabase.
-- =============================================================================

BEGIN;

-- 1. Quitar capacity_policy de la vista (CREATE OR REPLACE no permite eliminar
--    columnas; se recrea conservando consensus_date y se restauran los grants).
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
       moderation_hidden,
       consensus_date
FROM public.missions
WHERE status <> 'Suspendida';

GRANT SELECT ON public.public_missions TO anon, authenticated;

-- 2. Eliminar la restricción y la columna.
ALTER TABLE public.missions
    DROP CONSTRAINT IF EXISTS missions_capacity_policy_check;

ALTER TABLE public.missions
    DROP COLUMN IF EXISTS capacity_policy;

COMMIT;

-- Verificación: capacity_policy ausente y consensus_date presente.
SELECT column_name
  FROM information_schema.columns
 WHERE table_schema = 'public'
   AND table_name = 'public_missions'
   AND column_name IN ('consensus_date', 'capacity_policy')
 ORDER BY column_name;
