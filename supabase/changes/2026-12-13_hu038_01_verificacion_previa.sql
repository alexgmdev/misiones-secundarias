-- HU-038 · 01 · Verificación previa
-- Comprueba que existan las tablas/columnas que usará la migración.
-- Solo lectura: no modifica nada.
-- Ejecutar antes de 2026-12-13_hu038_02_migracion.sql

SELECT
    to_regclass('public.missions')                IS NOT NULL AS tabla_missions,
    to_regclass('public.applications')            IS NOT NULL AS tabla_applications,
    to_regclass('public.user_notifications')      IS NOT NULL AS tabla_user_notifications,
    to_regclass('public.mission_forum_questions') IS NOT NULL AS tabla_mission_forum_questions,
    EXISTS (
        SELECT 1 FROM information_schema.columns
         WHERE table_schema = 'public' AND table_name = 'missions'
           AND column_name = 'status'
    ) AS col_missions_status,
    EXISTS (
        SELECT 1 FROM information_schema.columns
         WHERE table_schema = 'public' AND table_name = 'missions'
           AND column_name = 'publisher_id'
    ) AS col_missions_publisher_id,
    EXISTS (
        SELECT 1 FROM information_schema.columns
         WHERE table_schema = 'public' AND table_name = 'applications'
           AND column_name = 'status'
    ) AS col_applications_status;

-- Resultado esperado: todas las columnas en TRUE.
-- Si alguna es FALSE, NO ejecutar la migración: falta el esquema base.
