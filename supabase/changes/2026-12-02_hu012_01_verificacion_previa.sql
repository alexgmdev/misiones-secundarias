-- HU-012 | Solo lectura. Ejecutar antes del 02.
-- El editor SQL solo muestra el resultado de la ÚLTIMA sentencia: este script es un único SELECT.
-- Verifica que las definiciones vivas de is_active_account() y get_my_account_status() sigan siendo las de
-- 2026-11-29_moderation_suspend_user.sql (el 02 las reemplaza y el 04 las restaura), que existan las tablas/funciones
-- de las que depende y que los nombres nuevos estén libres.
-- Esperado: todas las columnas en true y listo_para_migrar = true. Si es false, no continuar.
BEGIN TRANSACTION READ ONLY;

WITH f AS (
    SELECT
        p.oid, p.prosrc, p.prosecdef, p.provolatile, p.proconfig,
        regexp_replace(p.prosrc, '\s+', ' ', 'g') AS src
    FROM pg_proc AS p
    WHERE p.oid IN (to_regprocedure('public.is_active_account()'), to_regprocedure('public.get_my_account_status()'))
),
c AS (
    SELECT
        (
            SELECT src LIKE '%FROM public.profiles p WHERE p.id = auth.uid() AND NOT EXISTS (SELECT 1 FROM public.account_suspensions s WHERE s.user_id = p.id)%'
                AND src NOT LIKE '%account_deactivations%' AND prosecdef AND provolatile = 's' AND proconfig::text LIKE '%search_path=%'
            FROM f WHERE oid = to_regprocedure('public.is_active_account()')
        ) AS is_active_account_coincide,
        (
            SELECT src LIKE '%''Suspendida''%' AND src LIKE '%''Activa''%' AND src LIKE '%account_suspensions%'
                AND src NOT LIKE '%Desactivada%' AND prosecdef AND provolatile = 's' AND proconfig::text LIKE '%search_path=%'
            FROM f WHERE oid = to_regprocedure('public.get_my_account_status()')
        ) AS get_my_account_status_coincide,
        to_regclass('public.account_suspensions') IS NOT NULL AS suspensiones_existe,
        to_regclass('public.moderation_reports') IS NOT NULL AS reportes_existe,
        to_regclass('public.moderation_sanctions') IS NOT NULL AS sanciones_existe,
        to_regclass('public.profile_private') IS NOT NULL AS perfil_privado_existe,
        to_regclass('public.mission_abandonments') IS NOT NULL AS hu074_aplicado,
        (
            SELECT count(*) >= 12 FROM pg_policies
            WHERE schemaname = 'public' AND policyname LIKE 'active_account_required_%' AND permissive = 'RESTRICTIVE'
        ) AS politicas_restrictivas_presentes,
        to_regclass('public.account_deactivations') IS NULL AS tabla_nueva_libre,
        to_regprocedure('public.deactivate_account_internal(uuid,uuid,uuid,text)') IS NULL
            AND to_regprocedure('public.deactivate_my_account()') IS NULL
            AND to_regprocedure('public.moderator_deactivate_account(uuid,text)') IS NULL AS funciones_nuevas_libres,
        NOT EXISTS (
            SELECT 1 FROM pg_policies
            WHERE schemaname = 'storage' AND tablename = 'objects' AND policyname = 'avatars_delete_own'
        ) AS politica_avatar_libre
)
SELECT
    c.*,
    COALESCE(
        c.is_active_account_coincide AND c.get_my_account_status_coincide AND c.suspensiones_existe
        AND c.reportes_existe AND c.sanciones_existe AND c.perfil_privado_existe
        AND c.politicas_restrictivas_presentes AND c.tabla_nueva_libre AND c.funciones_nuevas_libres
        AND c.politica_avatar_libre,
        false
    ) AS listo_para_migrar
FROM c;

COMMIT;
