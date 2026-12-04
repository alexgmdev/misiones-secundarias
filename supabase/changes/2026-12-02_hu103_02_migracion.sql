-- HU-103 | Mis reportes. Ejecutar después del 01.
-- Agrega el RPC get_my_reports(): devuelve solo las 6 columnas públicas de los reportes del propio
-- usuario. No agrega ninguna política SELECT a moderation_reports. Nunca expone prioridad,
-- detalles, sanciones ni datos privados del denunciado.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
BEGIN
    IF to_regclass('public.moderation_reports') IS NULL
       OR to_regprocedure('public.is_active_account()') IS NULL THEN
        RAISE EXCEPTION 'HU-103: se requieren moderation_reports e is_active_account()';
    END IF;

    IF to_regprocedure('public.get_my_reports()') IS NOT NULL THEN
        RAISE EXCEPTION 'HU-103: ya existe get_my_reports(); revisar con el script 03';
    END IF;
END;
$preflight$;

CREATE FUNCTION public.get_my_reports()
RETURNS TABLE (
    id uuid,
    target_type text,
    target_label text,
    reason text,
    public_status text,
    created_at timestamptz
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $get$
BEGIN
    IF auth.uid() IS NULL OR NOT public.is_active_account() THEN
        RAISE EXCEPTION 'Sesión no válida' USING ERRCODE = '42501';
    END IF;

    RETURN QUERY
    SELECT
        r.id,
        r.target_type,
        COALESCE(
            CASE r.target_type
                WHEN 'Misión' THEN (
                    SELECT m.title
                    FROM public.missions AS m
                    WHERE r.target_id ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
                      AND m.id = r.target_id::uuid
                )
                WHEN 'Usuario' THEN (
                    SELECT COALESCE(NULLIF(btrim(p.nickname), ''), NULLIF(btrim(p.full_name), ''), 'Usuario')
                    FROM public.profiles AS p
                    WHERE r.target_id ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
                      AND p.id = r.target_id::uuid
                )
            END,
            'Contenido no disponible'
        ) AS target_label,
        r.reason,
        CASE r.status
            WHEN 'En revisión' THEN 'En revisión por moderación'
            WHEN 'Resuelto' THEN 'Resuelto'
            WHEN 'Desestimado' THEN 'Resuelto'
            ELSE 'Recibido'
        END AS public_status,
        r.created_at
    FROM public.moderation_reports AS r
    WHERE r.reporter_id = auth.uid()
    ORDER BY r.created_at DESC;
END;
$get$;

COMMENT ON FUNCTION public.get_my_reports()
IS 'HU-103: reportes enviados por el usuario actual con estado público; no expone prioridad ni sanciones';

REVOKE ALL ON FUNCTION public.get_my_reports() FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_my_reports() TO authenticated;

NOTIFY pgrst, 'reload schema';

COMMIT;
