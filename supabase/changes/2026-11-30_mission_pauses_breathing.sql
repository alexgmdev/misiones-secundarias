-- HU-056: agrega la pausa de respiración a las pausas de la misión.
-- Requiere 2026-11-17_mission_pauses.sql. Aplicar en coordinación con el Líder Técnico.
-- Idempotente: se puede ejecutar más de una vez. No modifica registros existentes.
ALTER TABLE public.mission_pauses DROP CONSTRAINT IF EXISTS mission_pauses_kind_check;
ALTER TABLE public.mission_pauses ADD CONSTRAINT mission_pauses_kind_check
    CHECK (kind IN ('socializacion', 'hidratacion', 'respiracion', 'pausa_breve'));
NOTIFY pgrst, 'reload schema';

-- Reversa (solo si es necesario):
-- DELETE FROM public.mission_pauses WHERE kind = 'respiracion';
-- ALTER TABLE public.mission_pauses DROP CONSTRAINT IF EXISTS mission_pauses_kind_check;
-- ALTER TABLE public.mission_pauses ADD CONSTRAINT mission_pauses_kind_check
--     CHECK (kind IN ('socializacion', 'hidratacion', 'pausa_breve'));
