-- =============================================================================
-- HU-022: fecha y hora a consensuar en el foro.
-- Aplicar con coordinación del Líder Técnico sobre la base compartida.
--
-- ORDEN: ejecutar este script ANTES de 2026-12-02_mission_capacity_policy.sql.
--        Ambos recrean public_missions y el segundo incluye consensus_date.
--
-- ADVERTENCIA: `missions.date_time` deja de ser NOT NULL. Las pantallas y casos
-- de uso que formatean o validan la fecha deben tolerar NULL (cambio de código
-- de esta misma HU). Las filas existentes no se modifican.
--
-- Idempotente: se puede ejecutar más de una vez.
-- =============================================================================

BEGIN;

ALTER TABLE public.missions
    ADD COLUMN IF NOT EXISTS consensus_date BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE public.missions
    ALTER COLUMN date_time DROP NOT NULL;

ALTER TABLE public.missions
    DROP CONSTRAINT IF EXISTS missions_date_by_consensus_check;

ALTER TABLE public.missions
    ADD CONSTRAINT missions_date_by_consensus_check CHECK (
        (consensus_date = true AND date_time IS NULL)
        OR (consensus_date = false AND date_time IS NOT NULL)
    );

COMMENT ON COLUMN public.missions.consensus_date IS
    'true cuando la fecha y hora se acordarán por votación en el foro (HU-022).';

-- La vista pública debe exponer la nueva columna. Se conserva `location` como
-- TEXT con la coordenada aproximada (ver 2026-11-21_missions_reward.sql).
CREATE OR REPLACE VIEW public.public_missions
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

COMMIT;

-- =============================================================================
-- Verificación (ejecutar después y adjuntar el resultado)
-- =============================================================================

-- 1. Columnas y nulabilidad de date_time.
SELECT column_name, data_type, is_nullable
  FROM information_schema.columns
 WHERE table_schema = 'public'
   AND table_name = 'missions'
   AND column_name IN ('date_time', 'consensus_date')
 ORDER BY column_name;

-- 2. Restricción de coherencia fecha/consenso.
SELECT conname, pg_get_constraintdef(oid) AS definicion
  FROM pg_constraint
 WHERE conrelid = 'public.missions'::regclass
   AND conname = 'missions_date_by_consensus_check';

-- 3. La vista expone consensus_date.
SELECT column_name
  FROM information_schema.columns
 WHERE table_schema = 'public'
   AND table_name = 'public_missions'
   AND column_name = 'consensus_date';

-- 4. No deben existir filas incoherentes.
SELECT count(*) AS filas_incoherentes
  FROM public.missions
 WHERE (consensus_date = true AND date_time IS NOT NULL)
    OR (consensus_date = false AND date_time IS NULL);
