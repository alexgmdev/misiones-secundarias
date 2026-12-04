-- =============================================================================
-- HU-037: comportamiento del cupo al completar el máximo.
-- Aplicar con coordinación del Líder Técnico sobre la base compartida.
--
-- ORDEN: ejecutar DESPUÉS de 2026-12-02_mission_consensus_date.sql, porque la
--        vista public_missions debe incluir consensus_date antes de recrearla
--        con capacity_policy.
--
-- ADVERTENCIA: no cambia el estado de las misiones existentes; todas quedan con
-- la política por defecto 'cerrar' (comportamiento actual). No hay pérdida de
-- datos.
--
-- Idempotente: se puede ejecutar más de una vez.
-- =============================================================================

BEGIN;

ALTER TABLE public.missions
    ADD COLUMN IF NOT EXISTS capacity_policy TEXT NOT NULL DEFAULT 'cerrar';

ALTER TABLE public.missions
    DROP CONSTRAINT IF EXISTS missions_capacity_policy_check;

ALTER TABLE public.missions
    ADD CONSTRAINT missions_capacity_policy_check CHECK (
        capacity_policy IN ('cerrar', 'lista_espera')
    );

COMMENT ON COLUMN public.missions.capacity_policy IS
    'Acción al completar el cupo: cerrar postulaciones o mantener lista de espera (HU-037).';

-- La vista pública expone la política para el detalle de la misión.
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
       consensus_date,
       capacity_policy
FROM public.missions
WHERE status <> 'Suspendida';

GRANT SELECT ON public.public_missions TO anon, authenticated;

COMMIT;

-- =============================================================================
-- Verificación (ejecutar después y adjuntar el resultado)
-- =============================================================================

-- 1. Columna y valor por defecto.
SELECT column_name, data_type, is_nullable, column_default
  FROM information_schema.columns
 WHERE table_schema = 'public'
   AND table_name = 'missions'
   AND column_name = 'capacity_policy';

-- 2. Restricción del dominio.
SELECT conname, pg_get_constraintdef(oid) AS definicion
  FROM pg_constraint
 WHERE conrelid = 'public.missions'::regclass
   AND conname = 'missions_capacity_policy_check';

-- 3. La vista expone capacity_policy y mantiene consensus_date.
SELECT column_name
  FROM information_schema.columns
 WHERE table_schema = 'public'
   AND table_name = 'public_missions'
   AND column_name IN ('consensus_date', 'capacity_policy')
 ORDER BY column_name;

-- 4. Distribución de la política (todas deben ser 'cerrar' tras la migración).
SELECT capacity_policy, count(*) AS total
  FROM public.missions
 GROUP BY capacity_policy;
