-- HU-071 | Verificación de solo lectura tras ejecutar 00a.
-- Esperado: TRUNCATE y TRIGGER false en ambos roles.
-- SELECT e INSERT se conservan: true para authenticated y false para anon.
-- UPDATE y DELETE siguen en false para ambos roles. Detenerse si difiere.
BEGIN TRANSACTION READ ONLY;

SELECT
    roles.rol,
    has_any_column_privilege(roles.rol, 'public.mission_logbooks', 'SELECT') AS lectura,
    has_any_column_privilege(roles.rol, 'public.mission_logbooks', 'INSERT') AS insercion,
    has_any_column_privilege(roles.rol, 'public.mission_logbooks', 'UPDATE') AS actualizacion,
    has_table_privilege(roles.rol, 'public.mission_logbooks', 'DELETE') AS borrado,
    has_table_privilege(roles.rol, 'public.mission_logbooks', 'TRUNCATE') AS truncado,
    has_table_privilege(roles.rol, 'public.mission_logbooks', 'TRIGGER') AS puede_crear_trigger
FROM (VALUES ('anon'), ('authenticated')) AS roles(rol)
ORDER BY roles.rol;

COMMIT;
