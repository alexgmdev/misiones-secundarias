-- HU-048 | Verificación posterior. Solo consulta metadatos.
-- Esperado: RLS activo, dos FK, una PK y un CHECK; ningún permiso directo
-- de lectura o escritura para anon/authenticated; ejecución solo autenticada.
BEGIN TRANSACTION READ ONLY;

SELECT c.relrowsecurity AS rls_activo,
       obj_description(c.oid, 'pg_class') AS identificacion
FROM pg_class AS c
WHERE c.oid = 'public.mission_arrival_confirmations'::regclass;

SELECT conname, pg_get_constraintdef(oid) AS definicion
FROM pg_constraint
WHERE conrelid = 'public.mission_arrival_confirmations'::regclass
ORDER BY conname;

SELECT rol,
       has_table_privilege(rol, 'public.mission_arrival_confirmations', 'SELECT') AS lectura,
       has_table_privilege(rol, 'public.mission_arrival_confirmations', 'INSERT') AS insercion,
       has_table_privilege(rol, 'public.mission_arrival_confirmations', 'UPDATE') AS actualizacion,
       has_table_privilege(rol, 'public.mission_arrival_confirmations', 'DELETE') AS borrado
FROM (VALUES ('anon'), ('authenticated')) AS roles(rol);

SELECT p.oid::regprocedure AS funcion,
       pg_get_userbyid(p.proowner) AS propietario, p.prosecdef AS security_definer,
       p.proconfig AS configuracion,
       has_function_privilege('anon', p.oid, 'EXECUTE') AS ejecuta_anon,
       has_function_privilege('authenticated', p.oid, 'EXECUTE') AS ejecuta_authenticated
FROM pg_proc AS p
WHERE p.oid IN ('public.get_pending_arrival_confirmations(uuid)'::regprocedure,
                'public.confirm_arrival(uuid,uuid)'::regprocedure)
ORDER BY funcion;

-- DETENER si hay errores o si los resultados difieren de lo esperado.
-- Antes de habilitar Android, probar con sesiones de prueba reales: A y B
-- aceptados y llegados, una cuenta de otra misión, autoconfirmación y reintento.
-- La cuenta del editor SQL no representa una sesión autenticada de la aplicación.
COMMIT;
