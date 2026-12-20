-- HU-081 a HU-086 | XP, niveles y marcos coleccionables.
-- Instalar después de HU-067 (verificaciones), HU-072 (marcas de tiempo) y de la verificación 01.
-- No modifica supabase/schema.sql. No aplicar dos veces: el preflight detiene una reinstalación.
-- Orden: tablas y columnas (a), funciones, trigger y retroactivo (b). Luego ejecutar el 03.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
BEGIN
    IF to_regclass('public.profiles') IS NULL
       OR to_regclass('public.missions') IS NULL
       OR to_regclass('public.applications') IS NULL
       OR to_regclass('public.mission_participation_verifications') IS NULL
       OR to_regclass('public.mission_lifecycle_times') IS NULL
       OR to_regclass('public.user_notifications') IS NULL
       OR to_regprocedure('public.verify_mission_participation(uuid,text)') IS NULL THEN
        RAISE EXCEPTION 'HU-081: faltan prerrequisitos (HU-067, HU-072 o user_notifications)';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_attribute
        WHERE attrelid = 'public.profiles'::regclass AND attname = 'level' AND NOT attisdropped
    ) THEN
        RAISE EXCEPTION 'HU-081: profiles.level no existe; revisar HU-042/043';
    END IF;

    IF to_regclass('public.collectible_frames') IS NOT NULL
       OR to_regclass('public.xp_events') IS NOT NULL
       OR EXISTS (
           SELECT 1 FROM pg_attribute
           WHERE attrelid = 'public.profiles'::regclass
             AND attname IN ('xp_total', 'equipped_frame') AND NOT attisdropped
       )
       OR to_regprocedure('public.xp_for_mission(text,bigint)') IS NOT NULL
       OR to_regprocedure('public.level_for_xp(integer)') IS NOT NULL
       OR to_regprocedure('public.award_mission_xp(uuid,boolean)') IS NOT NULL
       OR to_regprocedure('public.hu081_award_xp_on_verification()') IS NOT NULL
       OR to_regprocedure('public.get_my_progress()') IS NOT NULL
       OR to_regprocedure('public.mark_xp_seen(integer)') IS NOT NULL
       OR to_regprocedure('public.equip_frame(text)') IS NOT NULL
       OR to_regprocedure('public.unequip_frame()') IS NOT NULL THEN
        RAISE EXCEPTION 'HU-081: ya existe un objeto previsto; revisar con el script 03';
    END IF;

    -- Las funciones SECURITY DEFINER deben poder leer y escribir bajo RLS (como en HU-067).
    IF current_user IN ('anon', 'authenticated') OR EXISTS (
        SELECT 1
        FROM pg_class AS c
        CROSS JOIN pg_roles AS r
        WHERE c.oid IN ('public.profiles'::regclass,
                        'public.missions'::regclass,
                        'public.applications'::regclass,
                        'public.mission_lifecycle_times'::regclass,
                        'public.mission_participation_verifications'::regclass,
                        'public.user_notifications'::regclass)
          AND r.rolname = current_user
          AND NOT (r.rolsuper OR r.rolbypassrls OR (c.relowner = r.oid AND NOT c.relforcerowsecurity))
    ) THEN
        RAISE EXCEPTION 'HU-081: ejecutar con el propietario autorizado de las funciones';
    END IF;

    -- Las columnas nuevas solo serán seguras si el cliente no tiene UPDATE/INSERT de tabla.
    IF has_table_privilege('authenticated', 'public.profiles', 'UPDATE')
       OR has_table_privilege('authenticated', 'public.profiles', 'INSERT')
       OR has_table_privilege('anon', 'public.profiles', 'UPDATE')
       OR has_table_privilege('anon', 'public.profiles', 'INSERT') THEN
        RAISE EXCEPTION 'HU-081: profiles permite escritura de tabla a un rol cliente; corregir antes de instalar';
    END IF;
END;
$preflight$;

-- ---------------------------------------------------------------------------
-- (a) Catálogo, columnas de perfil y registro de eventos de XP.
-- ---------------------------------------------------------------------------
CREATE TABLE public.collectible_frames (
    code text PRIMARY KEY CHECK (code ~ '^[a-z]{2,20}$'),
    name text NOT NULL,
    required_level int NOT NULL UNIQUE CHECK (required_level >= 2)
);
COMMENT ON TABLE public.collectible_frames IS 'HU-082: catálogo de marcos coleccionables';

INSERT INTO public.collectible_frames (code, name, required_level) VALUES
    ('madera', 'Marco de Madera', 3),
    ('bronce', 'Marco de Bronce', 5),
    ('plata', 'Marco de Plata', 10),
    ('oro', 'Marco de Oro', 15),
    ('diamante', 'Marco de Diamante', 20);

-- Sin tabla de desbloqueos: un marco está desbloqueado si level_for_xp(xp_total) >= required_level.
ALTER TABLE public.profiles
    ADD COLUMN xp_total int NOT NULL DEFAULT 0
        CONSTRAINT profiles_xp_total_non_negative CHECK (xp_total >= 0),
    ADD COLUMN equipped_frame text NULL REFERENCES public.collectible_frames(code);

-- Registro histórico: application_id no tiene FK para que borrar una postulación no reste XP.
CREATE TABLE public.xp_events (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    application_id uuid NOT NULL UNIQUE,
    mission_id uuid NULL REFERENCES public.missions(id) ON DELETE SET NULL,
    xp int NOT NULL CHECK (xp BETWEEN 60 AND 160),
    xp_before int NOT NULL CHECK (xp_before >= 0),
    xp_after int NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    seen_at timestamptz NULL,
    CONSTRAINT xp_events_after_consistent CHECK (xp_after = xp_before + xp)
);
COMMENT ON TABLE public.xp_events IS 'HU-081: eventos de XP por participación verificada';
CREATE INDEX xp_events_user_unseen_idx ON public.xp_events (user_id) WHERE seen_at IS NULL;

-- Sin políticas: el cliente solo accede mediante las RPC SECURITY DEFINER.
ALTER TABLE public.collectible_frames ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.xp_events ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.collectible_frames, public.xp_events FROM PUBLIC, anon, authenticated;

COMMENT ON COLUMN public.profiles.level IS
    'OBSOLETA (HU-081, 2026-12-10): la app no la lee; el nivel se deriva de xp_total con public.level_for_xp. Eliminar en un change coordinado.';

-- ---------------------------------------------------------------------------
-- (b) Funciones, trigger, RPC y retroactivo.
-- ---------------------------------------------------------------------------

-- Base: campo 100, remota 60. Bonus: 1 XP por minuto completo real, tope 60.
-- Sin duración (NULL o negativa) solo se otorga la base.
CREATE FUNCTION public.xp_for_mission(p_modality text, p_duration_seconds bigint)
RETURNS int
LANGUAGE sql
IMMUTABLE
SET search_path = ''
AS $xp$
    SELECT (CASE WHEN p_modality = 'campo' THEN 100 ELSE 60 END
          + CASE WHEN p_duration_seconds >= 0
                 THEN LEAST(60, p_duration_seconds / 60)
                 ELSE 0 END)::int;
$xp$;

-- Nivel derivado de la XP: umbral acumulado del nivel L = 50·(L−1)·(L+2). Bucle entero, sin raíz.
CREATE FUNCTION public.level_for_xp(p_xp int)
RETURNS int
LANGUAGE plpgsql
IMMUTABLE
SET search_path = ''
AS $level$
DECLARE
    lvl int := 1;
BEGIN
    IF p_xp IS NULL OR p_xp < 0 THEN
        RETURN 1;
    END IF;
    -- Umbral del nivel lvl+1 = 50·lvl·(lvl+3); en bigint para evitar desbordes.
    WHILE p_xp >= 50::bigint * lvl * (lvl + 3) LOOP
        lvl := lvl + 1;
    END LOOP;
    RETURN lvl;
END;
$level$;

-- Lógica única de otorgamiento. Idempotente por postulación (xp_events.application_id UNIQUE).
-- p_retroactive = true: evento ya visto y sin notificaciones. Devuelve la XP otorgada (0 si no aplica).
CREATE FUNCTION public.award_mission_xp(p_application_id uuid, p_retroactive boolean)
RETURNS int
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $award$
DECLARE
    v_user_id uuid;
    v_mission_id uuid;
    v_modality text;
    v_duration bigint;
    v_xp int;
    v_before int;
    v_after int;
    v_event_id uuid;
BEGIN
    SELECT a.solver_id, a.mission_id, m.modality,
           CASE WHEN t.started_at IS NOT NULL
                     AND t.completed_at IS NOT NULL
                     AND t.completed_at >= t.started_at
                THEN floor(extract(epoch FROM t.completed_at - t.started_at))::bigint
           END
    INTO v_user_id, v_mission_id, v_modality, v_duration
    FROM public.applications AS a
    JOIN public.missions AS m ON m.id = a.mission_id
    LEFT JOIN public.mission_lifecycle_times AS t ON t.mission_id = a.mission_id
    WHERE a.id = p_application_id;

    IF NOT FOUND THEN
        RETURN 0;
    END IF;

    -- El bloqueo del perfil serializa verificaciones simultáneas y encadena xp_before.
    SELECT p.xp_total INTO v_before
    FROM public.profiles AS p
    WHERE p.id = v_user_id
    FOR UPDATE;

    IF NOT FOUND THEN
        RETURN 0;
    END IF;

    v_xp := public.xp_for_mission(v_modality, v_duration);
    v_after := v_before + v_xp;

    INSERT INTO public.xp_events (user_id, application_id, mission_id, xp, xp_before, xp_after, seen_at)
    VALUES (v_user_id, p_application_id, v_mission_id, v_xp, v_before, v_after,
            CASE WHEN p_retroactive THEN now() END)
    ON CONFLICT (application_id) DO NOTHING
    RETURNING id INTO v_event_id;

    IF v_event_id IS NULL THEN
        RETURN 0;
    END IF;

    UPDATE public.profiles SET xp_total = v_after WHERE id = v_user_id;

    IF NOT p_retroactive THEN
        INSERT INTO public.user_notifications (user_id, title, message, source_report_id)
        SELECT v_user_id,
               '¡Desbloqueaste el ' || f.name || '!',
               'Alcanzaste el nivel ' || f.required_level || '. Equípalo desde tu Mochila en Mi perfil.',
               NULL
        FROM public.collectible_frames AS f
        WHERE f.required_level > public.level_for_xp(v_before)
          AND f.required_level <= public.level_for_xp(v_after)
        ORDER BY f.required_level;
    END IF;

    RETURN v_xp;
END;
$award$;

-- Trigger defensivo: la acreditación de HU-067 es el hecho principal y nunca debe fallar por la XP.
-- Un error se registra como WARNING y se reconcilia con el retroactivo (ver script 03).
CREATE FUNCTION public.hu081_award_xp_on_verification()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $trigger$
BEGIN
    BEGIN
        PERFORM public.award_mission_xp(NEW.application_id, false);
    EXCEPTION WHEN OTHERS THEN
        RAISE WARNING 'HU-081: no se pudo otorgar XP a la postulación %: % (%)',
            NEW.application_id, SQLERRM, SQLSTATE;
    END;
    RETURN NULL;
END;
$trigger$;

-- Progreso propio. Sin sesión devuelve cero filas. unseen_xp_before es la XP previa al
-- evento no visto más antiguo (NULL si no hay).
CREATE FUNCTION public.get_my_progress()
RETURNS TABLE (xp_total int, equipped_frame text, unseen_xp_before int)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $progress$
    SELECT p.xp_total,
           p.equipped_frame,
           (SELECT min(e.xp_before)
            FROM public.xp_events AS e
            WHERE e.user_id = p.id AND e.seen_at IS NULL)
    FROM public.profiles AS p
    WHERE p.id = auth.uid();
$progress$;

-- Marca como vistos solo los eventos con xp_after <= p_up_to_xp: uno que llegue entre la
-- lectura y la marca no se pierde.
CREATE FUNCTION public.mark_xp_seen(p_up_to_xp int)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $seen$
DECLARE
    actor_id uuid := auth.uid();
BEGIN
    IF actor_id IS NULL THEN
        RAISE EXCEPTION 'Acción no autorizada' USING ERRCODE = '42501';
    END IF;

    UPDATE public.xp_events
    SET seen_at = now()
    WHERE user_id = actor_id
      AND seen_at IS NULL
      AND xp_after <= p_up_to_xp;
END;
$seen$;

CREATE FUNCTION public.equip_frame(p_code text)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $equip$
DECLARE
    actor_id uuid := auth.uid();
    frame_level int;
    current_xp int;
BEGIN
    IF actor_id IS NULL THEN
        RAISE EXCEPTION 'Acción no autorizada' USING ERRCODE = '42501';
    END IF;

    SELECT f.required_level INTO frame_level
    FROM public.collectible_frames AS f
    WHERE f.code = p_code;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Marco no disponible' USING ERRCODE = 'P0001';
    END IF;

    SELECT p.xp_total INTO current_xp
    FROM public.profiles AS p
    WHERE p.id = actor_id
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Acción no autorizada' USING ERRCODE = '42501';
    END IF;

    IF public.level_for_xp(current_xp) < frame_level THEN
        RAISE EXCEPTION 'Este marco aún está bloqueado' USING ERRCODE = 'P0001';
    END IF;

    UPDATE public.profiles SET equipped_frame = p_code WHERE id = actor_id;
END;
$equip$;

CREATE FUNCTION public.unequip_frame()
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $unequip$
DECLARE
    actor_id uuid := auth.uid();
BEGIN
    IF actor_id IS NULL THEN
        RAISE EXCEPTION 'Acción no autorizada' USING ERRCODE = '42501';
    END IF;

    UPDATE public.profiles SET equipped_frame = NULL WHERE id = actor_id;
END;
$unequip$;

REVOKE ALL ON FUNCTION public.xp_for_mission(text, bigint) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.level_for_xp(int) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.award_mission_xp(uuid, boolean) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.hu081_award_xp_on_verification() FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.get_my_progress() FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.mark_xp_seen(int) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.equip_frame(text) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.unequip_frame() FROM PUBLIC, anon, authenticated;

GRANT EXECUTE ON FUNCTION public.get_my_progress() TO authenticated;
GRANT EXECUTE ON FUNCTION public.mark_xp_seen(int) TO authenticated;
GRANT EXECUTE ON FUNCTION public.equip_frame(text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.unequip_frame() TO authenticated;

-- El trigger se crea ANTES del retroactivo: su bloqueo se mantiene hasta COMMIT, así ninguna
-- verificación concurrente queda fuera y ON CONFLICT evita duplicados.
CREATE TRIGGER hu081_award_xp_on_verification
AFTER INSERT ON public.mission_participation_verifications
FOR EACH ROW EXECUTE FUNCTION public.hu081_award_xp_on_verification();

-- Retroactivo: eventos ya vistos y sin notificaciones. Re-ejecutable para reconciliar.
DO $backfill$
BEGIN
    PERFORM public.award_mission_xp(v.application_id, true)
    FROM public.mission_participation_verifications AS v
    ORDER BY v.verified_at, v.application_id;
END;
$backfill$;

-- Fallar si una concesión heredada permite escribir las columnas nuevas o ejecutar funciones internas,
-- o si quedó alguna verificación sin su evento de XP.
DO $permissions$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM (VALUES ('anon'), ('authenticated')) AS r(rol)
        CROSS JOIN (VALUES ('xp_total'), ('equipped_frame')) AS c(columna)
        WHERE has_column_privilege(r.rol, 'public.profiles', c.columna, 'UPDATE')
           OR has_column_privilege(r.rol, 'public.profiles', c.columna, 'INSERT')
    ) THEN
        RAISE EXCEPTION 'HU-081: las columnas xp_total/equipped_frame son escribibles por un rol cliente';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM (VALUES ('anon'), ('authenticated')) AS r(rol)
        CROSS JOIN (VALUES ('public.collectible_frames'), ('public.xp_events')) AS t(tabla)
        WHERE has_any_column_privilege(r.rol, t.tabla, 'SELECT')
           OR has_any_column_privilege(r.rol, t.tabla, 'INSERT')
           OR has_any_column_privilege(r.rol, t.tabla, 'UPDATE')
           OR has_table_privilege(r.rol, t.tabla, 'DELETE')
           OR has_table_privilege(r.rol, t.tabla, 'TRUNCATE')
           OR has_table_privilege(r.rol, t.tabla, 'TRIGGER')
    ) THEN
        RAISE EXCEPTION 'HU-081: se encontraron permisos de cliente sobre las tablas nuevas';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM (VALUES ('anon'), ('authenticated')) AS r(rol)
        CROSS JOIN (VALUES
            ('public.xp_for_mission(text,bigint)'),
            ('public.level_for_xp(integer)'),
            ('public.award_mission_xp(uuid,boolean)'),
            ('public.hu081_award_xp_on_verification()')
        ) AS f(firma)
        WHERE has_function_privilege(r.rol, f.firma, 'EXECUTE')
    ) OR has_function_privilege('anon', 'public.get_my_progress()', 'EXECUTE')
      OR has_function_privilege('anon', 'public.mark_xp_seen(integer)', 'EXECUTE')
      OR has_function_privilege('anon', 'public.equip_frame(text)', 'EXECUTE')
      OR has_function_privilege('anon', 'public.unequip_frame()', 'EXECUTE') THEN
        RAISE EXCEPTION 'HU-081: permisos de EXECUTE fuera del contrato';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.mission_participation_verifications AS v
        WHERE NOT EXISTS (
            SELECT 1 FROM public.xp_events AS e WHERE e.application_id = v.application_id
        )
    ) THEN
        RAISE EXCEPTION 'HU-081: quedaron verificaciones sin evento de XP tras el retroactivo';
    END IF;
END;
$permissions$;

NOTIFY pgrst, 'reload schema';

COMMIT;
