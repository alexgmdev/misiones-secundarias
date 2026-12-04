-- HU-012 | Solo metadatos. No consulta datos de usuarios. Ejecutar después del 02.
-- El editor SQL solo muestra el resultado de la ÚLTIMA sentencia: este script es un único SELECT.
-- Esperado: una fila con todo_ok = true. Si todo_ok = false, detener y revisar cada columna.
-- Incluye no regresión: is_active_account() y get_my_account_status() siguen SECURITY DEFINER, STABLE, con
-- search_path fijo y EXECUTE solo para authenticated; las políticas restrictivas active_account_required_* no cambian.
BEGIN TRANSACTION READ ONLY;

WITH fn AS (
    SELECT
        p.oid, p.proname, p.prosecdef, p.provolatile, p.proconfig,
        regexp_replace(p.prosrc, '\s+', ' ', 'g') AS src,
        has_function_privilege('anon', p.oid, 'EXECUTE') AS ejecuta_anon,
        has_function_privilege('authenticated', p.oid, 'EXECUTE') AS ejecuta_authenticated,
        EXISTS (
            SELECT 1 FROM aclexplode(COALESCE(p.proacl, acldefault('f', p.proowner))) AS a
            WHERE a.grantee = 0 AND a.privilege_type = 'EXECUTE'
        ) AS ejecuta_public
    FROM pg_proc AS p
    WHERE p.oid IN (
        to_regprocedure('public.is_active_account()'),
        to_regprocedure('public.get_my_account_status()'),
        to_regprocedure('public.deactivate_account_internal(uuid,uuid,uuid,text)'),
        to_regprocedure('public.deactivate_my_account()'),
        to_regprocedure('public.moderator_deactivate_account(uuid,text)')
    )
),
c AS (
    SELECT
        (SELECT count(*) = 5 FROM fn) AS cinco_funciones,
        (SELECT bool_and(prosecdef AND proconfig::text LIKE '%search_path=%') FROM fn) AS todas_security_definer_search_path,
        (
            SELECT src LIKE '%account_suspensions%' AND src LIKE '%account_deactivations%' AND provolatile = 's'
                AND ejecuta_authenticated AND NOT ejecuta_anon AND NOT ejecuta_public
            FROM fn WHERE proname = 'is_active_account'
        ) AS is_active_account_ok,
        (
            SELECT src LIKE '%''Desactivada''%' AND src LIKE '%''Suspendida''%' AND src LIKE '%''Activa''%' AND provolatile = 's'
                AND ejecuta_authenticated AND NOT ejecuta_anon AND NOT ejecuta_public
            FROM fn WHERE proname = 'get_my_account_status'
        ) AS get_my_account_status_ok,
        (
            SELECT NOT ejecuta_authenticated AND NOT ejecuta_anon AND NOT ejecuta_public
            FROM fn WHERE proname = 'deactivate_account_internal'
        ) AS interna_sin_execute_clientes,
        (
            SELECT ejecuta_authenticated AND NOT ejecuta_anon AND NOT ejecuta_public
            FROM fn WHERE proname = 'deactivate_my_account'
        ) AS deactivate_my_account_solo_authenticated,
        (
            SELECT ejecuta_authenticated AND NOT ejecuta_anon AND NOT ejecuta_public
            FROM fn WHERE proname = 'moderator_deactivate_account'
        ) AS moderator_deactivate_solo_authenticated,
        to_regclass('public.account_deactivations') IS NOT NULL AS tabla_existe,
        COALESCE((SELECT relrowsecurity FROM pg_class WHERE oid = to_regclass('public.account_deactivations')), false) AS rls_activa,
        (
            SELECT count(*) = 0 FROM information_schema.table_privileges
            WHERE table_schema = 'public' AND table_name = 'account_deactivations'
              AND grantee IN ('anon', 'authenticated', 'PUBLIC')
        ) AS tabla_sin_privilegios_clientes,
        (
            SELECT count(*) >= 12 FROM pg_policies
            WHERE schemaname = 'public' AND policyname LIKE 'active_account_required_%' AND permissive = 'RESTRICTIVE'
        ) AS politicas_restrictivas_intactas,
        EXISTS (
            SELECT 1 FROM pg_policies
            WHERE schemaname = 'storage' AND tablename = 'objects' AND policyname = 'active_account_required_storage'
              AND permissive = 'RESTRICTIVE'
        ) AS politica_storage_restrictiva_intacta,
        EXISTS (
            SELECT 1 FROM pg_policies
            WHERE schemaname = 'storage' AND tablename = 'objects' AND policyname = 'avatars_delete_own' AND cmd = 'DELETE'
        ) AS politica_borrar_avatar
)
SELECT
    c.*,
    COALESCE(
        c.cinco_funciones AND c.todas_security_definer_search_path AND c.is_active_account_ok AND c.get_my_account_status_ok
        AND c.interna_sin_execute_clientes AND c.deactivate_my_account_solo_authenticated
        AND c.moderator_deactivate_solo_authenticated AND c.tabla_existe AND c.rls_activa
        AND c.tabla_sin_privilegios_clientes AND c.politicas_restrictivas_intactas
        AND c.politica_storage_restrictiva_intacta AND c.politica_borrar_avatar,
        false
    ) AS todo_ok
FROM c;

COMMIT;
