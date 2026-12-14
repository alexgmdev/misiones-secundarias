-- HU-096 | Comprueba categoría de texto, protección del rol y disponibilidad de la firma.
-- Esperado: relaciones presentes, las dos verificaciones en true y consulta_hu096 en null.
BEGIN TRANSACTION READ ONLY;

WITH relaciones AS (
    SELECT to_regclass('public.missions') AS missions,
           to_regclass('public.profiles') AS profiles
)
SELECT r.missions AS misiones,
       r.profiles AS perfiles,
       EXISTS (
           SELECT 1 FROM pg_attribute AS a
           WHERE a.attrelid = r.missions AND a.attname = 'category'
             AND NOT a.attisdropped AND a.atttypid = 'text'::regtype
       ) AS categoria_texto,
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
       to_regprocedure('public.get_mission_category_distribution()') AS consulta_hu096
FROM relaciones AS r;

COMMIT;
