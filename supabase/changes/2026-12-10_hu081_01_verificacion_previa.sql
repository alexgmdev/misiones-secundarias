-- HU-081 | Verificación previa a la migración de XP, niveles y marcos coleccionables.
-- Solo metadatos y conteos agregados; sin datos personales.
-- Esperado en el primer resultado: indicadores de dependencias y de permisos TRUE y los
-- objetos nuevos NULL/FALSE. Detener si difiere. Si los objetos ya existen, revisar el 03; no repetir el 02.
-- Anotar `comentario_level_actual`: el 04 lo restaura al revertir.
BEGIN TRANSACTION READ ONLY;

SELECT
    to_regclass('public.mission_participation_verifications') IS NOT NULL AS verificaciones_existe,
    to_regclass('public.mission_lifecycle_times') IS NOT NULL AS marcas_tiempo_existe,
    to_regclass('public.user_notifications') IS NOT NULL AS notificaciones_existe,
    to_regprocedure('public.verify_mission_participation(uuid,text)') IS NOT NULL AS rpc_verificacion_existe,
    EXISTS (
        SELECT 1 FROM pg_attribute
        WHERE attrelid = 'public.missions'::regclass AND attname = 'modality' AND NOT attisdropped
    ) AS modalidad_existe,
    (
        SELECT format_type(a.atttypid, a.atttypmod)
        FROM pg_attribute AS a
        WHERE a.attrelid = 'public.profiles'::regclass AND a.attname = 'level' AND NOT a.attisdropped
    ) AS tipo_profiles_level,
    (
        SELECT col_description('public.profiles'::regclass, a.attnum)
        FROM pg_attribute AS a
        WHERE a.attrelid = 'public.profiles'::regclass AND a.attname = 'level' AND NOT a.attisdropped
    ) AS comentario_level_actual,
    NOT has_table_privilege('authenticated', 'public.profiles', 'UPDATE')
        AND NOT has_table_privilege('authenticated', 'public.profiles', 'INSERT')
        AND NOT has_table_privilege('anon', 'public.profiles', 'UPDATE')
        AND NOT has_table_privilege('anon', 'public.profiles', 'INSERT')
        AS profiles_sin_escritura_general,
    (
        SELECT coalesce(bool_and(NOT has_column_privilege('authenticated', a.attrelid, a.attnum, 'UPDATE')
                                 OR a.attname IN ('nickname', 'gender', 'description', 'avatar_id', 'photo_url')), false)
        FROM pg_attribute AS a
        WHERE a.attrelid = 'public.profiles'::regclass AND a.attnum > 0 AND NOT a.attisdropped
    ) AS update_cliente_solo_columnas_conocidas,
    EXISTS (
        SELECT 1
        FROM pg_class AS c CROSS JOIN pg_roles AS r
        WHERE c.oid = 'public.profiles'::regclass AND r.rolname = current_user
          AND (r.rolsuper OR r.rolbypassrls OR (c.relowner = r.oid AND NOT c.relforcerowsecurity))
    ) AS propietario_autorizado,
    to_regclass('public.collectible_frames') AS tabla_marcos,
    to_regclass('public.xp_events') AS tabla_eventos,
    EXISTS (
        SELECT 1 FROM pg_attribute
        WHERE attrelid = 'public.profiles'::regclass
          AND attname IN ('xp_total', 'equipped_frame') AND NOT attisdropped
    ) AS columnas_nuevas_ya_existen,
    to_regprocedure('public.xp_for_mission(text,bigint)') AS fn_xp,
    to_regprocedure('public.level_for_xp(integer)') AS fn_nivel,
    to_regprocedure('public.award_mission_xp(uuid,boolean)') AS fn_otorgar,
    to_regprocedure('public.get_my_progress()') AS rpc_progreso,
    to_regprocedure('public.mark_xp_seen(integer)') AS rpc_visto,
    to_regprocedure('public.equip_frame(text)') AS rpc_equipar,
    to_regprocedure('public.unequip_frame()') AS rpc_desequipar;

-- Triggers actuales de profiles: revisar que ninguno reaccione de forma inesperada a UPDATE de xp_total.
SELECT t.tgname AS trigger, t.tgenabled AS habilitado, t.tgtype AS tipo,
       p.oid::regprocedure AS funcion
FROM pg_trigger AS t
JOIN pg_proc AS p ON p.oid = t.tgfoid
WHERE t.tgrelid = 'public.profiles'::regclass AND NOT t.tgisinternal
ORDER BY t.tgname;

-- Vista previa agregada del retroactivo (misma fórmula que xp_for_mission).
WITH base AS (
    SELECT a.solver_id,
           (CASE WHEN m.modality = 'campo' THEN 100 ELSE 60 END
            + CASE WHEN t.started_at IS NOT NULL AND t.completed_at IS NOT NULL
                        AND t.completed_at >= t.started_at
                   THEN LEAST(60, floor(extract(epoch FROM t.completed_at - t.started_at) / 60))
                   ELSE 0 END)::int AS xp
    FROM public.mission_participation_verifications AS v
    JOIN public.applications AS a ON a.id = v.application_id
    JOIN public.missions AS m ON m.id = a.mission_id
    LEFT JOIN public.mission_lifecycle_times AS t ON t.mission_id = a.mission_id
)
SELECT count(*) AS verificaciones_a_reconciliar,
       count(DISTINCT solver_id) AS usuarios_con_xp,
       coalesce(sum(xp), 0) AS xp_total_a_otorgar
FROM base;

COMMIT;
