-- HU-038 · 03 · Verificación posterior
-- Confirma que la función y el trigger quedaron creados correctamente.
-- Solo lectura: no modifica nada.

-- 1) Función creada y marcada como SECURITY DEFINER
SELECT
    p.proname                                   AS funcion,
    p.prosecdef                                 AS security_definer,
    p.proconfig                                 AS configuracion
FROM pg_proc p
JOIN pg_namespace n ON n.oid = p.pronamespace
WHERE n.nspname = 'public'
  AND p.proname = 'notify_mission_cancelled_by_publisher';

-- Resultado esperado: 1 fila, security_definer = TRUE.

-- 2) Trigger activo sobre public.missions
SELECT
    t.tgname                          AS trigger,
    pg_get_triggerdef(t.oid)          AS definicion,
    t.tgenabled                       AS habilitado
FROM pg_trigger t
JOIN pg_class c ON c.oid = t.tgrelid
JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE n.nspname = 'public'
  AND c.relname = 'missions'
  AND t.tgname = 'missions_cancel_notify';

-- Resultado esperado: 1 fila, habilitado = 'O' (origen / enabled).

-- 3) Sin permiso de ejecución directa para clientes
SELECT
    has_function_privilege('authenticated',
        'public.notify_mission_cancelled_by_publisher()', 'EXECUTE') AS authenticated_puede_ejecutar;

-- Resultado esperado: FALSE.

-- 4) Misiones cancelables con postulantes activos (útiles para prueba manual)
SELECT
    m.id                                    AS mission_id,
    m.title                                 AS titulo,
    m.status                                AS estado,
    count(a.id) FILTER (WHERE a.status = 'Aceptado')  AS aceptados,
    count(a.id) FILTER (WHERE a.status = 'Postulado') AS postulados
FROM public.missions m
LEFT JOIN public.applications a ON a.mission_id = m.id
WHERE m.status IN ('Publicada', 'Asignada')
GROUP BY m.id, m.title, m.status
ORDER BY aceptados DESC, postulados DESC;
