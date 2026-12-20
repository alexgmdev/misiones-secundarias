-- HU-069 | Verificación puntual de solo lectura tras instalar HU-068.
-- Esperado: RLS activo, sin escritura de clientes en strikes y objetos HU-069 NULL.
-- Detenerse ante diferencias. No lee registros ni datos personales.
BEGIN TRANSACTION READ ONLY;

WITH tabla AS (
    SELECT oid, relrowsecurity AS rls_activo
    FROM pg_class WHERE oid = to_regclass('public.mission_lateness_strikes')
),
permisos AS (
    SELECT roles.rol,
           has_any_column_privilege(roles.rol, t.oid, 'SELECT') AS lectura,
           has_any_column_privilege(roles.rol, t.oid, 'INSERT') AS insercion,
           has_any_column_privilege(roles.rol, t.oid, 'UPDATE') AS actualizacion,
           has_table_privilege(roles.rol, t.oid, 'DELETE') AS borrado,
           has_table_privilege(roles.rol, t.oid, 'TRUNCATE') AS truncado,
           has_table_privilege(roles.rol, t.oid, 'TRIGGER') AS crear_trigger
    FROM tabla AS t
    CROSS JOIN (VALUES ('anon'), ('authenticated')) AS roles(rol)
)
SELECT
    to_regclass('public.mission_lateness_strikes') AS registro_strikes,
    (SELECT rls_activo FROM tabla) AS rls_strikes_activo,
    (SELECT jsonb_agg(to_jsonb(p) ORDER BY p.rol) FROM permisos AS p) AS permisos_strikes,
    to_regclass('public.mission_strike_appeals') AS registro_descargos,
    to_regprocedure('public.submit_mission_strike_appeal(uuid,text)') AS envio_descargo;

COMMIT;
