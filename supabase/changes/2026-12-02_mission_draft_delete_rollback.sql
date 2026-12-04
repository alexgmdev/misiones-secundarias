-- =============================================================================
-- Reversa de: 2026-12-02_mission_draft_delete.sql
--
-- Quita el permiso y la política de borrado de borradores propios.
-- ADVERTENCIA: la app dejará de poder eliminar borradores (la sección
-- "Tus borradores" mostrará un error al intentarlo).
--
-- Idempotente. Ejecución manual en el SQL editor de Supabase.
-- =============================================================================

BEGIN;

DROP POLICY IF EXISTS "Publishers can delete own drafts" ON public.missions;

REVOKE DELETE ON public.missions FROM authenticated;

COMMIT;
