-- HU-097 | Agrega una consulta mensual de misiones creadas y perfiles registrados.
-- No modifica tablas, políticas, triggers ni filas.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $prerequisites$
BEGIN
    IF to_regclass('public.profiles') IS NULL
       OR to_regclass('public.missions') IS NULL THEN
        RAISE EXCEPTION 'HU-097: faltan las tablas de perfiles o misiones';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM (VALUES ('public.missions'::regclass), ('public.profiles'::regclass)) AS required(table_id)
        WHERE NOT EXISTS (
            SELECT 1 FROM pg_attribute AS a
            WHERE a.attrelid = required.table_id AND a.attname = 'created_at'
              AND NOT a.attisdropped AND a.atttypid = 'timestamptz'::regtype
        )
    ) THEN
        RAISE EXCEPTION 'HU-097: se esperaba created_at de tipo timestamptz en ambas tablas';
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
        RAISE EXCEPTION 'HU-097: revisar la protección de profiles.role antes de exponer métricas';
    END IF;

    IF to_regprocedure('public.get_operational_metrics_comparison(date,date)') IS NOT NULL THEN
        RAISE EXCEPTION 'HU-097: la rutina ya existe; revisar su origen y ejecutar la verificación posterior';
    END IF;
END;
$prerequisites$;

CREATE FUNCTION public.get_operational_metrics_comparison(p_period_a date, p_period_b date)
RETURNS jsonb
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
SET row_security = off
AS $metrics$
DECLARE
    actor_id uuid := auth.uid();
    start_a timestamptz;
    end_a timestamptz;
    start_b timestamptz;
    end_b timestamptz;
    result jsonb;
BEGIN
    IF actor_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM public.profiles AS p WHERE p.id = actor_id AND p.role = 'moderator'
    ) THEN
        RAISE EXCEPTION 'Solo los moderadores pueden consultar estas métricas' USING ERRCODE = '42501';
    END IF;

    IF p_period_a IS NULL OR p_period_b IS NULL
       OR NOT isfinite(p_period_a) OR NOT isfinite(p_period_b)
       OR extract(day FROM p_period_a) <> 1 OR extract(day FROM p_period_b) <> 1 THEN
        RAISE EXCEPTION 'Indica el primer día de cada mes' USING ERRCODE = '22023';
    END IF;

    -- Cada intervalo incluye su inicio y excluye el primer instante del mes siguiente.
    -- Los meses iguales son válidos y producen los mismos conteos en ambos lados.
    start_a := p_period_a::timestamp AT TIME ZONE 'America/Bogota';
    end_a := (p_period_a + interval '1 month') AT TIME ZONE 'America/Bogota';
    start_b := p_period_b::timestamp AT TIME ZONE 'America/Bogota';
    end_b := (p_period_b + interval '1 month') AT TIME ZONE 'America/Bogota';

    -- Las dos tablas aportan únicamente conteos. Se incluyen los borradores.
    WITH mission_counts AS (
        SELECT count(*) FILTER (WHERE m.created_at >= start_a AND m.created_at < end_a) AS a,
               count(*) FILTER (WHERE m.created_at >= start_b AND m.created_at < end_b) AS b
        FROM public.missions AS m
        WHERE (m.created_at >= start_a AND m.created_at < end_a)
           OR (m.created_at >= start_b AND m.created_at < end_b)
    ), user_counts AS (
        SELECT count(*) FILTER (WHERE p.created_at >= start_a AND p.created_at < end_a) AS a,
               count(*) FILTER (WHERE p.created_at >= start_b AND p.created_at < end_b) AS b
        FROM public.profiles AS p
        WHERE (p.created_at >= start_a AND p.created_at < end_a)
           OR (p.created_at >= start_b AND p.created_at < end_b)
    )
    SELECT jsonb_build_object(
        'missions_a', m.a, 'missions_b', m.b,
        'users_a', u.a, 'users_b', u.b
    )
    INTO result
    FROM mission_counts AS m
    CROSS JOIN user_counts AS u;

    RETURN result;
END;
$metrics$;

COMMENT ON FUNCTION public.get_operational_metrics_comparison(date,date) IS
    'HU-097: comparación mensual de misiones creadas y perfiles registrados para moderación';

REVOKE ALL ON FUNCTION public.get_operational_metrics_comparison(date,date)
FROM PUBLIC, anon, authenticated, service_role;
GRANT EXECUTE ON FUNCTION public.get_operational_metrics_comparison(date,date) TO authenticated;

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
    ) OR has_function_privilege('anon', 'public.get_operational_metrics_comparison(date,date)', 'EXECUTE')
       OR NOT has_function_privilege('authenticated', 'public.get_operational_metrics_comparison(date,date)', 'EXECUTE') THEN
        RAISE EXCEPTION 'HU-097: revisar propietario y permisos efectivos de la rutina';
    END IF;
END;
$permissions$;

COMMIT;
