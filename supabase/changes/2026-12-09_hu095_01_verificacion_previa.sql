-- HU-095 | Verifica requisitos y permisos antes de instalar la RPC.
-- Esperado: relaciones presentes, timestamps y trigger correctos, rol protegido,
-- marcas HU-072 privadas y RPC ausente. Detener ante cualquier discrepancia.
BEGIN TRANSACTION READ ONLY;

WITH relaciones AS (
    SELECT to_regclass('public.missions') AS missions,
           to_regclass('public.mission_lifecycle_times') AS lifecycle,
           to_regclass('public.profiles') AS profiles
)
SELECT r.missions AS misiones,
       r.lifecycle AS marcas_hu072,
       r.profiles AS perfiles,
       EXISTS (
           SELECT 1 FROM pg_attribute AS a
           WHERE a.attrelid = r.missions AND a.attname = 'created_at'
             AND NOT a.attisdropped AND a.atttypid = 'timestamptz'::regtype
       ) AS creacion_timestamptz,
       EXISTS (
           SELECT 1 FROM pg_attribute AS a
           WHERE a.attrelid = r.lifecycle AND a.attname = 'completed_at'
             AND NOT a.attisdropped AND a.atttypid = 'timestamptz'::regtype
       ) AS cierre_timestamptz,
       EXISTS (
           SELECT 1 FROM pg_trigger AS t
           WHERE t.tgrelid = r.missions AND t.tgname = 'hu072_record_mission_lifecycle_times'
             AND t.tgfoid = to_regprocedure('public.record_mission_lifecycle_times()')
             AND t.tgenabled IN ('O', 'A') AND NOT t.tgisinternal
       ) AS captura_hu072_activa,
       CASE WHEN r.profiles IS NOT NULL THEN NOT EXISTS (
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
       ) END AS rol_protegido,
       CASE WHEN r.profiles IS NOT NULL THEN (
           SELECT jsonb_agg(jsonb_build_object(
               'rol', client.role_name,
               'actualiza_role', has_column_privilege(client.role_name, r.profiles, 'role', 'UPDATE'),
               'inserta_role', has_column_privilege(client.role_name, r.profiles, 'role', 'INSERT')
           ) ORDER BY client.role_name)
           FROM (VALUES ('anon'), ('authenticated')) AS client(role_name)
       ) END AS permisos_rol_cliente,
       (
           SELECT coalesce(jsonb_agg(jsonb_build_object(
               'politica', p.policyname, 'operacion', p.cmd, 'roles', p.roles,
               'uso', p.qual, 'comprobacion', p.with_check
           ) ORDER BY p.policyname), '[]'::jsonb)
           FROM pg_policies AS p
           WHERE p.schemaname = 'public' AND p.tablename = 'profiles'
             AND p.cmd IN ('INSERT', 'UPDATE', 'ALL')
       ) AS politicas_escritura_perfiles,
       CASE WHEN r.lifecycle IS NOT NULL THEN
           EXISTS (SELECT 1 FROM pg_class AS c WHERE c.oid = r.lifecycle AND c.relrowsecurity)
           AND NOT has_any_column_privilege('anon', r.lifecycle, 'SELECT')
           AND NOT has_any_column_privilege('authenticated', r.lifecycle, 'SELECT')
       END AS marcas_privadas,
       to_regprocedure('public.get_mission_activity_by_day(date)') AS consulta_hu095
FROM relaciones AS r;

COMMIT;
