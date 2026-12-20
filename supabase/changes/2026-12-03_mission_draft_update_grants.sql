-- =============================================================================
-- Permisos de edición de borradores propios (apoyo a "Tus borradores").
-- Aplicar con coordinación del Líder Técnico sobre la base compartida.
--
-- Contexto:
--   `public.missions` tiene RLS por publicador y GRANT UPDATE por columnas
--   (status, title, description, requirements, category, reward).
--   El flujo `updateMissionDraft` también escribe:
--     modality, date_time, location, meeting_point, max_participants,
--     consensus_date.
--   Sin privilegio sobre esas columnas, PostgREST rechaza el UPDATE con
--   "permission denied" y el botón "Guardar cambios" no funciona.
--
--   El GRANT DELETE y su política están en
--   2026-12-02_mission_draft_delete.sql; este script no los duplica.
--
-- ADVERTENCIAS:
--   * Otorga UPDATE sobre `consensus_date` para permitir marcar/desmarcar la
--     fecha consensuada al editar (HU-022). El repositorio debe incluir
--     `set("consensus_date", ...)` en updateMissionDraft para aprovecharlo;
--     sin ese cambio la columna conserva su valor anterior.
--   * No otorga UPDATE sobre publisher_id, created_at ni moderation_hidden.
--   * La política RLS vigente permite al publicador actualizar sus propias
--     misiones; estas columnas son editables por su dueño.
--
-- Idempotente: se puede ejecutar más de una vez.
-- =============================================================================

BEGIN;

-- Prerrequisito: la columna consensus_date viene de HU-022.
DO $migration$
BEGIN
    IF NOT EXISTS (
        SELECT 1
          FROM information_schema.columns
         WHERE table_schema = 'public'
           AND table_name = 'missions'
           AND column_name = 'consensus_date'
    ) THEN
        RAISE EXCEPTION
            'Falta public.missions.consensus_date: aplica 2026-12-02_mission_consensus_date.sql antes de este script.';
    END IF;
END
$migration$;

GRANT UPDATE (
    modality,
    date_time,
    location,
    meeting_point,
    max_participants,
    consensus_date
) ON public.missions TO authenticated;

COMMIT;

-- =============================================================================
-- Verificación (ejecutar después y adjuntar el resultado)
-- =============================================================================

-- 1. El rol authenticated puede actualizar cada columna del flujo de edición.
SELECT c.column_name,
       has_column_privilege(
           'authenticated', 'public.missions', c.column_name, 'UPDATE'
       ) AS puede_actualizar
  FROM (VALUES
            ('modality'),
            ('date_time'),
            ('location'),
            ('meeting_point'),
            ('max_participants'),
            ('consensus_date')
       ) AS c(column_name)
 ORDER BY c.column_name;
-- Esperado: 6 filas con puede_actualizar = true.

-- 2. Permisos previos intactos (no deben perderse).
SELECT c.column_name,
       has_column_privilege(
           'authenticated', 'public.missions', c.column_name, 'UPDATE'
       ) AS puede_actualizar
  FROM (VALUES
            ('status'),
            ('title'),
            ('description'),
            ('requirements'),
            ('category'),
            ('reward')
       ) AS c(column_name)
 ORDER BY c.column_name;
-- Esperado: 6 filas con puede_actualizar = true.

-- 3. La vista pública expone consensus_date (necesario para precargar).
SELECT column_name
  FROM information_schema.columns
 WHERE table_schema = 'public'
   AND table_name = 'public_missions'
   AND column_name = 'consensus_date';
-- Esperado: 1 fila. Si no devuelve filas, aplica
-- 2026-12-02_mission_consensus_date.sql.

-- 4. Restricción de coherencia fecha/consenso (debe seguir existiendo).
SELECT conname, pg_get_constraintdef(oid) AS definicion
  FROM pg_constraint
 WHERE conrelid = 'public.missions'::regclass
   AND conname = 'missions_date_by_consensus_check';
