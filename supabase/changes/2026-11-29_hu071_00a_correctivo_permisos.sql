-- HU-071 | Correctivo previo de permisos sobre mission_logbooks.
-- Ejecutar antes de 00b y 01. RLS no controla TRUNCATE.
-- Solo revoca las concesiones directas de administración a los roles cliente.
BEGIN;
SET LOCAL lock_timeout = '5s';

REVOKE TRUNCATE, TRIGGER ON TABLE public.mission_logbooks FROM anon, authenticated;

-- Si queda una concesión efectiva por otra vía, detener la transacción.
-- Revisar su origen antes de tocar roles compartidos o privilegios de PUBLIC.
DO $verify$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM (VALUES ('anon'), ('authenticated')) AS roles(rol)
        WHERE has_table_privilege(roles.rol, 'public.mission_logbooks', 'TRUNCATE')
           OR has_table_privilege(roles.rol, 'public.mission_logbooks', 'TRIGGER')
    ) THEN
        RAISE EXCEPTION 'HU-071: persisten permisos administrativos efectivos sobre la bitácora';
    END IF;
END;
$verify$;

COMMIT;
