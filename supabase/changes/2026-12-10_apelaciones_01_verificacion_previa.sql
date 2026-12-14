-- HU-102, 107, 112 y 113 | Verificación previa (solo lectura).
SELECT
    to_regclass('public.user_appeals') IS NOT NULL
    AND to_regclass('public.account_suspensions') IS NOT NULL
    AND to_regclass('public.account_deactivations') IS NOT NULL
    AND to_regclass('public.moderation_sanctions') IS NOT NULL
    AND to_regclass('public.user_notifications') IS NOT NULL
    AND to_regprocedure('public.submit_account_appeal(text)') IS NOT NULL
    AND to_regprocedure('public.is_active_account()') IS NOT NULL
    AND to_regprocedure('public.resolve_account_appeal(uuid,boolean,text)') IS NULL AS listo_para_migrar;
