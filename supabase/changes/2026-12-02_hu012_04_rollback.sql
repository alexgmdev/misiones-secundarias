-- HU-012 | Reversión manual con aprobación.
-- Aborta si account_deactivations tiene filas: revertir devolvería el acceso a cuentas ya anonimizadas
-- (y perdería el registro). En ese caso resolver manualmente antes.
-- Restaura las definiciones originales de is_active_account() y get_my_account_status()
-- (2026-11-29_moderation_suspend_user.sql) y elimina lo agregado por el 02.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
BEGIN
    IF to_regclass('public.account_deactivations') IS NOT NULL
       AND EXISTS (SELECT 1 FROM public.account_deactivations) THEN
        RAISE EXCEPTION 'HU-012 rollback: account_deactivations contiene registros; no se revierte para no reactivar cuentas anonimizadas';
    END IF;
END;
$preflight$;

CREATE OR REPLACE FUNCTION public.is_active_account()
RETURNS BOOLEAN
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.profiles p
         WHERE p.id = auth.uid()
           AND NOT EXISTS (SELECT 1 FROM public.account_suspensions s WHERE s.user_id = p.id)
    );
$$;
REVOKE ALL ON FUNCTION public.is_active_account() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.is_active_account() TO authenticated;

CREATE OR REPLACE FUNCTION public.get_my_account_status()
RETURNS TEXT
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
    SELECT CASE WHEN EXISTS (
        SELECT 1 FROM public.account_suspensions WHERE user_id = auth.uid()
    ) THEN 'Suspendida' ELSE 'Activa' END;
$$;
REVOKE ALL ON FUNCTION public.get_my_account_status() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_my_account_status() TO authenticated;

DROP FUNCTION IF EXISTS public.moderator_deactivate_account(UUID, TEXT);
DROP FUNCTION IF EXISTS public.deactivate_my_account();
DROP FUNCTION IF EXISTS public.deactivate_account_internal(UUID, UUID, UUID, TEXT);
DROP TABLE IF EXISTS public.account_deactivations;
DROP POLICY IF EXISTS "avatars_delete_own" ON storage.objects;

NOTIFY pgrst, 'reload schema';

COMMIT;
