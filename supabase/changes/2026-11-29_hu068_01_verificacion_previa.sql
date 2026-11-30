-- HU-068 | Verificación puntual de solo lectura tras HU-048 y HU-072.
-- Esperado: tres prerrequisitos TRUE y los tres objetos HU-068 NULL.
BEGIN TRANSACTION READ ONLY;

SELECT
    EXISTS (
        SELECT 1 FROM pg_trigger AS t
        WHERE t.tgrelid = to_regclass('public.applications')
          AND t.tgname = 'enforce_application_client_write'
          AND t.tgenabled IN ('O', 'A')
          AND t.tgtype = 23
          AND t.tgqual IS NULL
          AND t.tgattr::text = ''
          AND t.tgfoid = to_regprocedure('public.enforce_application_client_write()')
    ) AS correctivo_asistencia_activo,
    EXISTS (
        SELECT 1 FROM pg_attribute
        WHERE attrelid = to_regclass('public.applications')
          AND attname = 'arrived_at'
          AND atttypid = 'timestamptz'::regtype
          AND NOT attisdropped
    ) AS llegada_disponible,
    EXISTS (
        SELECT 1 FROM pg_attribute
        WHERE attrelid = to_regclass('public.mission_lifecycle_times')
          AND attname = 'started_at'
          AND atttypid = 'timestamptz'::regtype
          AND NOT attisdropped
    ) AS inicio_real_disponible,
    to_regclass('public.mission_lateness_strikes') AS registro_strikes,
    to_regprocedure('public.get_mission_strike_candidates(uuid)') AS consulta_publicador,
    to_regprocedure('public.assign_mission_lateness_strike(uuid,uuid,text)') AS asignacion;

COMMIT;
-- Detener ante diferencias. Si ya existen los objetos, revisar con el 03.
