-- HU-096 | Crea una RPC que devuelve un objeto JSON con la distribución completa.
-- No modifica tablas, políticas, triggers ni filas de la base de datos.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $prerequisites$
BEGIN
    IF to_regclass('public.profiles') IS NULL
       OR to_regclass('public.missions') IS NULL THEN
        RAISE EXCEPTION 'HU-096: faltan las tablas de perfiles o misiones';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_attribute AS a
        WHERE a.attrelid = 'public.missions'::regclass AND a.attname = 'category'
          AND NOT a.attisdropped AND a.atttypid = 'text'::regtype
    ) THEN
        RAISE EXCEPTION 'HU-096: se esperaba missions.category de tipo text';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM (VALUES ('anon'), ('authenticated')) AS client(role_name)
        WHERE has_column_privilege(client.role_name, 'public.profiles', 'role', 'UPDATE')
           OR (
               has_column_privilege(client.role_name, 'public.profiles', 'role', 'INSERT')
               AND (
                   NOT EXISTS (
                       SELECT 1 FROM pg_class AS c
                       WHERE c.oid = 'public.profiles'::regclass AND c.relrowsecurity
                   )
                   OR EXISTS (
                       SELECT 1
                       FROM pg_policy AS policy
                       CROSS JOIN LATERAL unnest(policy.polroles) AS target(role_id)
                       WHERE policy.polrelid = 'public.profiles'::regclass
                         AND policy.polcmd IN ('a', '*')
                         AND policy.polpermissive
                         AND CASE WHEN target.role_id = 0 THEN true
                                  ELSE pg_has_role(client.role_name, target.role_id, 'USAGE')
                             END
                   )
               )
           )
    ) THEN
        RAISE EXCEPTION 'HU-096: revisar la protección de profiles.role antes de exponer métricas';
    END IF;

    IF to_regprocedure('public.get_mission_category_distribution()') IS NOT NULL THEN
        RAISE EXCEPTION 'HU-096: la rutina ya existe; revisar su origen y ejecutar la verificación posterior';
    END IF;
END;
$prerequisites$;

CREATE FUNCTION public.get_mission_category_distribution()
RETURNS jsonb
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
SET row_security = off
AS $metrics$
DECLARE
    actor_id uuid := auth.uid();
    result jsonb;
BEGIN
    IF actor_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM public.profiles AS p WHERE p.id = actor_id AND p.role = 'moderator'
    ) THEN
        RAISE EXCEPTION 'Solo los moderadores pueden consultar estas métricas' USING ERRCODE = '42501';
    END IF;

    -- Se cuentan todas las misiones, incluidos los borradores. Los nombres
    -- vacíos conservan una clave nula, distinta de un nombre escrito por el usuario.
    WITH normalized AS (
        SELECT nullif(regexp_replace(m.category, '^[[:space:]]+|[[:space:]]+$', '', 'g'), '') AS label
        FROM public.missions AS m
    ), grouped AS (
        SELECT lower(n.label) COLLATE pg_catalog."C" AS category_key,
               min(n.label COLLATE pg_catalog."C") AS label,
               count(*) AS mission_count
        FROM normalized AS n
        GROUP BY 1
    )
    SELECT jsonb_build_object(
        'total_missions', coalesce(sum(g.mission_count), 0),
        'categories', coalesce(jsonb_agg(
            jsonb_build_object('category', g.label, 'mission_count', g.mission_count)
            ORDER BY g.mission_count DESC, g.category_key NULLS LAST
        ), '[]'::jsonb)
    )
    INTO result
    FROM grouped AS g;

    RETURN result;
END;
$metrics$;

COMMENT ON FUNCTION public.get_mission_category_distribution() IS
    'HU-096: distribución global de misiones por categoría para moderación';

REVOKE ALL ON FUNCTION public.get_mission_category_distribution()
FROM PUBLIC, anon, authenticated, service_role;
GRANT EXECUTE ON FUNCTION public.get_mission_category_distribution() TO authenticated;

DO $permissions$
BEGIN
    -- Si el propietario queda sujeto a RLS, fallar en vez de reportar un total parcial.
    IF EXISTS (
        SELECT 1 FROM pg_class AS c
        JOIN pg_roles AS owner_role ON owner_role.rolname = current_user
        WHERE c.oid IN ('public.profiles'::regclass, 'public.missions'::regclass)
          AND c.relrowsecurity
          AND NOT (owner_role.rolsuper OR owner_role.rolbypassrls
                   OR (NOT c.relforcerowsecurity AND pg_has_role(current_user, c.relowner, 'USAGE')))
    ) OR has_function_privilege('anon', 'public.get_mission_category_distribution()', 'EXECUTE')
       OR NOT has_function_privilege('authenticated', 'public.get_mission_category_distribution()', 'EXECUTE') THEN
        RAISE EXCEPTION 'HU-096: revisar propietario y permisos efectivos de la rutina';
    END IF;
END;
$permissions$;

COMMIT;
