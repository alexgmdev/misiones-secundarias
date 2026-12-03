-- =============================================================================
-- Eliminación de borradores propios (apoyo a la sección "Tus borradores").
-- Aplicar con coordinación del Líder Técnico sobre la base compartida.
--
-- La tabla `missions` solo tenía GRANT SELECT y UPDATE por columnas; sin
-- GRANT DELETE, PostgREST rechaza el borrado aunque la RLS lo permita.
--
-- Idempotente: se puede ejecutar más de una vez.
-- =============================================================================

BEGIN;

GRANT DELETE ON public.missions TO authenticated;

DROP POLICY IF EXISTS "Publishers can delete own drafts" ON public.missions;

CREATE POLICY "Publishers can delete own drafts"
ON public.missions
FOR DELETE TO authenticated
USING (
    auth.uid() = publisher_id
    AND status = 'Borrador'
);

COMMIT;

-- =============================================================================
-- Verificación (ejecutar después y adjuntar el resultado)
-- =============================================================================

-- 1. El rol authenticated tiene privilegio DELETE sobre missions.
SELECT grantee, privilege_type
  FROM information_schema.role_table_grants
 WHERE table_schema = 'public'
   AND table_name = 'missions'
   AND grantee = 'authenticated'
   AND privilege_type = 'DELETE';

-- 2. Existe la política de borrado de borradores propios.
SELECT polname, pg_get_expr(polqual, polrelid) AS condicion
  FROM pg_policy
 WHERE polrelid = 'public.missions'::regclass
   AND polcmd = 'd';
