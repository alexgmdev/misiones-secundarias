-- HU-071 | Solo confirma prerrequisitos aún no cubiertos por el diagnóstico:
-- instalación de HU-067, colisiones de nombres y permisos TRUNCATE/TRIGGER.
-- Esperado: objetos HU-067 presentes, objeto/política HU-071 ausentes y
-- sin_permisos_administrativos = true. Detenerse ante cualquier diferencia.
BEGIN TRANSACTION READ ONLY;

SELECT
    to_regclass('public.mission_participation_verifications') AS acreditaciones_hu067,
    to_regprocedure('public.verify_mission_participation(uuid,text)') AS validacion_hu067,
    to_regprocedure('public.has_mission_participation_verification(uuid)') AS consulta_hu071,
    EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public'
          AND tablename = 'mission_logbooks'
          AND policyname = 'hu071_require_verified_participation'
    ) AS politica_hu071_existe,
    NOT EXISTS (
        SELECT 1
        FROM (VALUES ('anon'), ('authenticated')) AS roles(rol)
        WHERE has_table_privilege(roles.rol, 'public.mission_logbooks', 'TRUNCATE')
           OR has_table_privilege(roles.rol, 'public.mission_logbooks', 'TRIGGER')
    ) AS sin_permisos_administrativos;

COMMIT;
