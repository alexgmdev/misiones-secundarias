-- =============================================================================
-- Reversa de: 2026-12-03_mission_draft_update_grants.sql
--
-- Quita el permiso de actualización de las columnas usadas al editar
-- borradores propios.
--
-- ADVERTENCIA: "Guardar cambios" en la sección "Tus borradores" dejará de
-- funcionar (la app mostrará un error al intentar actualizar). Publicar,
-- eliminar y el resto de flujos conservan sus permisos.
--
-- Idempotente. Ejecución manual en el SQL editor de Supabase.
-- =============================================================================

BEGIN;

REVOKE UPDATE (
    modality,
    date_time,
    location,
    meeting_point,
    max_participants,
    consensus_date
) ON public.missions FROM authenticated;

COMMIT;
