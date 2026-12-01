-- HU-067 | Verificación previa de prerrequisitos pendientes. Solo metadatos.
-- La estructura de missions/applications y sus estados ya se diagnosticaron.
-- Esperado: todos los indicadores TRUE y los cuatro objetos previstos NULL.
-- Detener si difiere. Si los objetos ya existen, revisar el 03; no repetir el 02.
BEGIN TRANSACTION READ ONLY;

WITH permisos AS (
    SELECT a.attname AS columna,
           has_column_privilege('authenticated', a.attrelid, a.attnum, 'INSERT') AS insercion,
           has_column_privilege('authenticated', a.attrelid, a.attnum, 'UPDATE') AS actualizacion
    FROM pg_attribute AS a
    WHERE a.attrelid = 'public.applications'::regclass
      AND a.attnum > 0
      AND NOT a.attisdropped
)
SELECT
    (    SELECT EXISTS (
        SELECT 1
        FROM pg_class AS c
        JOIN pg_trigger AS t ON t.tgrelid = c.oid
        JOIN pg_proc AS p ON p.oid = t.tgfoid
        WHERE c.oid = 'public.applications'::regclass
          AND c.relrowsecurity
          AND t.tgname = 'enforce_application_client_write'
          AND t.tgenabled IN ('O', 'A')
          AND t.tgtype = 23 -- BEFORE INSERT OR UPDATE, FOR EACH ROW
          AND t.tgnargs = 0
          AND t.tgqual IS NULL
          AND t.tgattr::text = ''
          AND p.oid = to_regprocedure('public.enforce_application_client_write()')
          AND p.proowner = c.relowner
          AND NOT p.prosecdef
    )) AS trigger_seguridad_activo,
    NOT has_table_privilege('authenticated', 'public.applications', 'INSERT')
        AS sin_insert_general,
    NOT has_table_privilege('authenticated', 'public.applications', 'UPDATE')
        AS sin_update_general,
    NOT EXISTS (
    SELECT 1
    FROM (VALUES ('anon'), ('authenticated')) AS r(rol)
    WHERE has_table_privilege(r.rol, 'public.applications', 'TRUNCATE')
       OR has_table_privilege(r.rol, 'public.applications', 'TRIGGER')
    ) AS sin_truncate_ni_trigger,
    coalesce(bool_and(
        insercion = (columna IN ('mission_id', 'solver_id'))
        AND actualizacion = (columna IN ('status', 'is_on_way', 'arrived_at'))
    ), false) AS permisos_por_columna_correctos,
    to_regprocedure('pg_catalog.gen_random_uuid()') IS NOT NULL AS generador_disponible,
    to_regclass('public.mission_completion_codes') AS registro_codigos,
    to_regclass('public.mission_participation_verifications') AS registro_acreditaciones,
    to_regprocedure('public.issue_mission_completion_code(uuid)') AS emision,
    to_regprocedure('public.verify_mission_participation(uuid,text)') AS validacion
FROM permisos;

COMMIT;
