-- HU-081 | Verificación posterior de la migración de XP, niveles y marcos coleccionables.
-- Solo metadatos y funciones puras: no modifica datos ni devuelve información personal.
-- Ejecutar con el propietario de las funciones (las funciones internas no tienen EXECUTE de cliente).
-- Esperado: todos los indicadores TRUE, `verificaciones_sin_xp` = 0, `perfiles_descuadrados` = 0
-- y `todo_ok` = TRUE. Si `verificaciones_sin_xp` > 0, reconciliar con
--   SELECT public.award_mission_xp(v.application_id, true)
--   FROM public.mission_participation_verifications AS v
--   WHERE NOT EXISTS (SELECT 1 FROM public.xp_events AS e WHERE e.application_id = v.application_id);
-- La tabla de casos de nivel es la misma que usa `LevelCalculatorTest` en la app.
BEGIN TRANSACTION READ ONLY;

WITH roles_cliente AS (
    SELECT rol FROM (VALUES ('anon'), ('authenticated')) AS r(rol)
),
tablas_nuevas AS (
    SELECT c.oid, c.relname, c.relrowsecurity
    FROM pg_class AS c
    WHERE c.oid IN (to_regclass('public.collectible_frames'), to_regclass('public.xp_events'))
),
-- Cuatro RPC de cliente: SECURITY DEFINER, search_path vacío, EXECUTE solo para authenticated.
rpc_cliente AS (
    SELECT p.oid, p.prosecdef, p.proconfig,
           has_function_privilege('authenticated', p.oid, 'EXECUTE') AS ejecuta_authenticated,
           has_function_privilege('anon', p.oid, 'EXECUTE') AS ejecuta_anon,
           EXISTS (
               SELECT 1
               FROM aclexplode(coalesce(p.proacl, acldefault('f', p.proowner))) AS acl
               WHERE acl.grantee = 0
           ) AS ejecuta_public
    FROM pg_proc AS p
    WHERE p.oid IN (
        to_regprocedure('public.get_my_progress()'),
        to_regprocedure('public.mark_xp_seen(integer)'),
        to_regprocedure('public.equip_frame(text)'),
        to_regprocedure('public.unequip_frame()')
    )
),
-- Funciones internas: ningún rol cliente ni PUBLIC puede ejecutarlas.
rutinas_internas AS (
    SELECT p.oid,
           has_function_privilege('authenticated', p.oid, 'EXECUTE') AS ejecuta_authenticated,
           has_function_privilege('anon', p.oid, 'EXECUTE') AS ejecuta_anon,
           EXISTS (
               SELECT 1
               FROM aclexplode(coalesce(p.proacl, acldefault('f', p.proowner))) AS acl
               WHERE acl.grantee = 0
           ) AS ejecuta_public
    FROM pg_proc AS p
    WHERE p.oid IN (
        to_regprocedure('public.xp_for_mission(text,bigint)'),
        to_regprocedure('public.level_for_xp(integer)'),
        to_regprocedure('public.award_mission_xp(uuid,boolean)'),
        to_regprocedure('public.hu081_award_xp_on_verification()')
    )
),
-- Tabla compartida con LevelCalculatorTest: (xp, nivel, XP dentro del nivel, XP para el siguiente).
casos_nivel(xp, nivel, en_nivel, para_siguiente) AS (
    VALUES (0, 1, 0, 200), (199, 1, 199, 200), (200, 2, 0, 300), (499, 2, 299, 300),
           (500, 3, 0, 400), (1250, 4, 350, 500), (1399, 4, 499, 500), (1400, 5, 0, 600),
           (5400, 10, 0, 1100), (11900, 15, 0, 1600), (20900, 20, 0, 2100)
),
-- Fórmula de XP (D12): modalidad, duración en segundos (NULL = sin marcas) y XP esperada.
casos_xp(modalidad, segundos, esperado) AS (
    VALUES ('campo', NULL::bigint, 100), ('campo', 0::bigint, 100), ('campo', 59::bigint, 100),
           ('campo', 1800::bigint, 130), ('campo', 10800::bigint, 160),
           ('remota', NULL::bigint, 60), ('remota', 0::bigint, 60), ('remota', 59::bigint, 60),
           ('remota', 1800::bigint, 90), ('remota', 10800::bigint, 120)
),
detalle AS (
SELECT
    (SELECT count(*) = 2 AND bool_and(relrowsecurity) FROM tablas_nuevas)
        AS rls_activo_en_tablas_nuevas,
    NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public' AND tablename IN ('collectible_frames', 'xp_events')
    ) AS sin_politicas_directas,
    NOT EXISTS (
        SELECT 1
        FROM tablas_nuevas AS t CROSS JOIN roles_cliente AS r
        WHERE has_any_column_privilege(r.rol, t.oid, 'SELECT')
           OR has_any_column_privilege(r.rol, t.oid, 'INSERT')
           OR has_any_column_privilege(r.rol, t.oid, 'UPDATE')
           OR has_table_privilege(r.rol, t.oid, 'DELETE')
           OR has_table_privilege(r.rol, t.oid, 'TRUNCATE')
           OR has_table_privilege(r.rol, t.oid, 'TRIGGER')
    ) AS sin_privilegios_cliente_en_tablas_nuevas,
    (
        SELECT count(*) = 2
        FROM pg_attribute AS a
        WHERE a.attrelid = 'public.profiles'::regclass
          AND a.attname IN ('xp_total', 'equipped_frame')
          AND NOT a.attisdropped
    ) AS columnas_nuevas_existen,
    NOT EXISTS (
        SELECT 1
        FROM roles_cliente AS r CROSS JOIN (VALUES ('xp_total'), ('equipped_frame')) AS c(columna)
        WHERE has_column_privilege(r.rol, 'public.profiles', c.columna, 'UPDATE')
           OR has_column_privilege(r.rol, 'public.profiles', c.columna, 'INSERT')
    ) AS columnas_nuevas_sin_escritura_cliente,
    NOT has_table_privilege('authenticated', 'public.profiles', 'UPDATE')
        AND NOT has_table_privilege('authenticated', 'public.profiles', 'INSERT')
        AS profiles_sin_escritura_general,
    EXISTS (
        SELECT 1 FROM pg_constraint AS k
        WHERE k.conrelid = 'public.profiles'::regclass
          AND k.contype = 'f'
          AND k.confrelid = to_regclass('public.collectible_frames')
    ) AS fk_marco_equipado,
    (SELECT count(*) = 4
            AND bool_and(prosecdef)
            AND bool_and(coalesce(proconfig @> ARRAY['search_path=""'], false))
            AND bool_and(ejecuta_authenticated AND NOT ejecuta_anon AND NOT ejecuta_public)
     FROM rpc_cliente) AS rpc_cliente_correctas,
    (SELECT count(*) = 4
            AND bool_and(NOT ejecuta_authenticated AND NOT ejecuta_anon AND NOT ejecuta_public)
     FROM rutinas_internas) AS funciones_internas_sin_execute_cliente,
    EXISTS (
        SELECT 1
        FROM pg_trigger AS t
        WHERE t.tgrelid = 'public.mission_participation_verifications'::regclass
          AND t.tgname = 'hu081_award_xp_on_verification'
          AND NOT t.tgisinternal
          AND t.tgenabled IN ('O', 'A')
          AND t.tgtype = 5 -- AFTER INSERT, FOR EACH ROW
          AND t.tgfoid = to_regprocedure('public.hu081_award_xp_on_verification()')
    ) AS trigger_activo,
    (
        SELECT coalesce(jsonb_agg(jsonb_build_array(f.code, f.name, f.required_level)
                                  ORDER BY f.required_level), '[]'::jsonb)
               = '[["madera","Marco de Madera",3],["bronce","Marco de Bronce",5],
                   ["plata","Marco de Plata",10],["oro","Marco de Oro",15],
                   ["diamante","Marco de Diamante",20]]'::jsonb
        FROM public.collectible_frames AS f
    ) AS catalogo_exacto,
    (
        SELECT count(*) = 11
               AND bool_and(
                   public.level_for_xp(c.xp) = c.nivel
                   AND c.xp - 50 * (c.nivel - 1) * (c.nivel + 2) = c.en_nivel
                   AND 100 * (c.nivel + 1) = c.para_siguiente
               )
        FROM casos_nivel AS c
    ) AS casos_nivel_ok,
    (
        SELECT count(*) = 10
               AND bool_and(public.xp_for_mission(c.modalidad, c.segundos) = c.esperado)
        FROM casos_xp AS c
    ) AS casos_xp_ok,
    (
        SELECT count(*)
        FROM public.mission_participation_verifications AS v
        WHERE NOT EXISTS (
            SELECT 1 FROM public.xp_events AS e WHERE e.application_id = v.application_id
        )
    ) AS verificaciones_sin_xp,
    (
        SELECT count(*)
        FROM public.profiles AS p
        WHERE p.xp_total IS DISTINCT FROM coalesce(
            (SELECT sum(e.xp) FROM public.xp_events AS e WHERE e.user_id = p.id), 0)
    ) AS perfiles_descuadrados,
    coalesce(col_description('public.profiles'::regclass, (
        SELECT a.attnum FROM pg_attribute AS a
        WHERE a.attrelid = 'public.profiles'::regclass AND a.attname = 'level'
    )), '') LIKE 'OBSOLETA (HU-081%' AS comentario_level_obsoleto
)
SELECT
    d.*,
    coalesce(
        d.rls_activo_en_tablas_nuevas AND d.sin_politicas_directas
        AND d.sin_privilegios_cliente_en_tablas_nuevas AND d.columnas_nuevas_existen
        AND d.columnas_nuevas_sin_escritura_cliente AND d.profiles_sin_escritura_general
        AND d.fk_marco_equipado AND d.rpc_cliente_correctas
        AND d.funciones_internas_sin_execute_cliente AND d.trigger_activo
        AND d.catalogo_exacto AND d.casos_nivel_ok AND d.casos_xp_ok
        AND d.verificaciones_sin_xp = 0 AND d.perfiles_descuadrados = 0
        AND d.comentario_level_obsoleto,
        false
    ) AS todo_ok
FROM detalle AS d;

COMMIT;
