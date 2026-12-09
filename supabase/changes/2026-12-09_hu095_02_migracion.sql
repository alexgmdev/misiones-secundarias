-- HU-095 | La vista de métricas recibe una fila agregada por día local.
-- Requiere HU-072 aplicada y autorización de moderador protegida.
-- No cambia datos, triggers, permisos de tablas ni políticas existentes.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $prerequisites$
BEGIN
    IF to_regclass('public.profiles') IS NULL
       OR to_regclass('public.missions') IS NULL
       OR to_regclass('public.mission_lifecycle_times') IS NULL THEN
        RAISE EXCEPTION 'HU-095: faltan las tablas de perfiles, misiones o marcas de HU-072';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM (VALUES
            ('public.missions'::regclass, 'created_at'),
            ('public.mission_lifecycle_times'::regclass, 'completed_at')
        ) AS required(relation_id, column_name)
        WHERE NOT EXISTS (
            SELECT 1 FROM pg_attribute AS a
            WHERE a.attrelid = required.relation_id AND a.attname = required.column_name
              AND NOT a.attisdropped AND a.atttypid = 'timestamptz'::regtype
        )
    ) OR NOT EXISTS (
        SELECT 1 FROM pg_trigger AS t
        WHERE t.tgrelid = 'public.missions'::regclass
          AND t.tgname = 'hu072_record_mission_lifecycle_times'
          AND t.tgfoid = to_regprocedure('public.record_mission_lifecycle_times()')
          AND t.tgenabled IN ('O', 'A') AND NOT t.tgisinternal
    ) THEN
        RAISE EXCEPTION 'HU-095: revisar tipos de fechas y trigger de HU-072';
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
        RAISE EXCEPTION 'HU-095: revisar la protección de profiles.role antes de exponer métricas';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_class AS c
        WHERE c.oid = 'public.mission_lifecycle_times'::regclass AND c.relrowsecurity
    ) OR has_any_column_privilege('anon', 'public.mission_lifecycle_times', 'SELECT')
      OR has_any_column_privilege('authenticated', 'public.mission_lifecycle_times', 'SELECT') THEN
        RAISE EXCEPTION 'HU-095: revisar la privacidad de las marcas de HU-072';
    END IF;

    IF to_regprocedure('public.get_mission_activity_by_day(date)') IS NOT NULL THEN
        RAISE EXCEPTION 'HU-095: la rutina ya existe; ejecutar verificación posterior y revisar su origen';
    END IF;
END;
$prerequisites$;

CREATE FUNCTION public.get_mission_activity_by_day(p_month_start date)
RETURNS TABLE (activity_date date, created_count bigint, completed_count bigint)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
SET row_security = off
AS $metrics$
DECLARE
    actor_id uuid := auth.uid();
    next_month date;
    start_instant timestamptz;
    end_instant timestamptz;
BEGIN
    IF actor_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM public.profiles AS p WHERE p.id = actor_id AND p.role = 'moderator'
    ) THEN
        RAISE EXCEPTION 'Solo los moderadores pueden consultar estas métricas' USING ERRCODE = '42501';
    END IF;

    IF p_month_start IS NULL OR NOT isfinite(p_month_start)
       OR extract(day FROM p_month_start) <> 1 THEN
        RAISE EXCEPTION 'Indica el primer día del mes' USING ERRCODE = '22023';
    END IF;

    -- Intervalo semiabierto: desde medianoche local hasta la del mes siguiente.
    next_month := (p_month_start + interval '1 month')::date;
    start_instant := p_month_start::timestamp AT TIME ZONE 'America/Bogota';
    end_instant := next_month::timestamp AT TIME ZONE 'America/Bogota';

    RETURN QUERY
    WITH created AS (
        -- Una fila creada cuenta aunque la misión siga en borrador.
        SELECT (m.created_at AT TIME ZONE 'America/Bogota')::date AS day, count(*) AS total
        FROM public.missions AS m
        WHERE m.created_at >= start_instant AND m.created_at < end_instant
        GROUP BY 1
    ), completed AS (
        -- Las marcas ausentes quedan fuera del intervalo y del conteo.
        SELECT (t.completed_at AT TIME ZONE 'America/Bogota')::date AS day, count(*) AS total
        FROM public.mission_lifecycle_times AS t
        WHERE t.completed_at >= start_instant AND t.completed_at < end_instant
        GROUP BY 1
    )
    SELECT p_month_start + calendar.offset_days,
           coalesce(c.total, 0::bigint),
           coalesce(f.total, 0::bigint)
    FROM generate_series(0, next_month - p_month_start - 1) AS calendar(offset_days)
    LEFT JOIN created AS c ON c.day = p_month_start + calendar.offset_days
    LEFT JOIN completed AS f ON f.day = p_month_start + calendar.offset_days
    ORDER BY calendar.offset_days;
END;
$metrics$;

COMMENT ON FUNCTION public.get_mission_activity_by_day(date) IS
    'HU-095: series diarias de misiones creadas y completadas para moderación';

REVOKE ALL ON FUNCTION public.get_mission_activity_by_day(date)
FROM PUBLIC, anon, authenticated, service_role;
GRANT EXECUTE ON FUNCTION public.get_mission_activity_by_day(date) TO authenticated;

DO $permissions$
BEGIN
    -- row_security=off hace fallar una consulta sometida a RLS en vez de entregar un parcial.
    IF EXISTS (
        SELECT 1 FROM pg_class AS c
        JOIN pg_roles AS owner_role ON owner_role.rolname = current_user
        WHERE c.oid IN ('public.profiles'::regclass, 'public.missions'::regclass,
                        'public.mission_lifecycle_times'::regclass)
          AND c.relrowsecurity
          AND NOT (owner_role.rolsuper OR owner_role.rolbypassrls
                   OR (NOT c.relforcerowsecurity AND pg_has_role(current_user, c.relowner, 'USAGE')))
    ) OR has_function_privilege('anon', 'public.get_mission_activity_by_day(date)', 'EXECUTE')
       OR NOT has_function_privilege('authenticated', 'public.get_mission_activity_by_day(date)', 'EXECUTE') THEN
        RAISE EXCEPTION 'HU-095: revisar propietario y permisos efectivos de la rutina';
    END IF;
END;
$permissions$;

COMMIT;
