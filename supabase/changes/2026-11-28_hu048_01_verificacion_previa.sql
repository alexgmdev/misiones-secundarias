-- HU-048 | Verificación previa. Ejecutar antes de la migración.
-- Solo lee metadatos de postulaciones y de los objetos previstos.
BEGIN TRANSACTION READ ONLY;

SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'applications'
ORDER BY ordinal_position;

SELECT policyname, permissive, roles, cmd, qual, with_check
FROM pg_policies
WHERE schemaname = 'public' AND tablename = 'applications'
ORDER BY policyname;

SELECT
    has_column_privilege('authenticated', 'public.applications', 'status', 'UPDATE') AS puede_actualizar_status,
    has_column_privilege('authenticated', 'public.applications', 'arrived_at', 'UPDATE') AS puede_actualizar_arrived_at;

-- En una instalación inicial se esperan tres valores NULL.
SELECT to_regclass('public.mission_arrival_confirmations') AS registro,
       to_regprocedure('public.get_pending_arrival_confirmations(uuid)') AS consulta,
       to_regprocedure('public.confirm_arrival(uuid,uuid)') AS confirmacion;

-- DETENER si falta arrived_at (timestamptz), si hay objetos de origen desconocido
-- o si una política permite al solucionador cambiar su propio status.
-- Revisar también políticas ALL y permisos heredados. UPDATE(status) es legítimo
-- para el publicador bajo su política, pero no debe permitir autoaceptación.
COMMIT;
