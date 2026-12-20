-- HU-098 | Reportar misión (el RPC también sirve a HU-099, reportar usuario). Ejecutar después del 01.
-- Agrega un índice único parcial y el RPC submit_moderation_report. No revoca el INSERT
-- ni la política existentes de moderation_reports (otros flujos pueden depender de ellos).
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $preflight$
BEGIN
    IF to_regclass('public.moderation_reports') IS NULL
       OR to_regprocedure('public.is_active_account()') IS NULL THEN
        RAISE EXCEPTION 'HU-098: se requieren moderation_reports e is_active_account()';
    END IF;

    IF to_regclass('public.moderation_reports_open_unique') IS NOT NULL
       OR to_regprocedure('public.submit_moderation_report(text,uuid,text,text)') IS NOT NULL THEN
        RAISE EXCEPTION 'HU-098: ya existe un objeto previsto; revisar con el script 03';
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.moderation_reports
        WHERE status IN ('Pendiente', 'En revisión')
        GROUP BY reporter_id, target_type, target_id
        HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'HU-098: hay reportes abiertos duplicados; resolverlos (ver script 01)';
    END IF;
END;
$preflight$;

CREATE UNIQUE INDEX moderation_reports_open_unique
ON public.moderation_reports (reporter_id, target_type, target_id)
WHERE status IN ('Pendiente', 'En revisión');

CREATE FUNCTION public.submit_moderation_report(
    p_target_type text,
    p_target_id uuid,
    p_reason text,
    p_details text
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $submit$
DECLARE
    v_uid uuid := auth.uid();
    v_details text := NULLIF(btrim(COALESCE(p_details, '')), '');
    v_priority text;
    v_id uuid;
BEGIN
    IF v_uid IS NULL OR NOT public.is_active_account() THEN
        RAISE EXCEPTION 'Sesión no válida' USING ERRCODE = '42501';
    END IF;

    IF p_target_type IS NULL OR p_target_type NOT IN ('Misión', 'Usuario') OR p_target_id IS NULL THEN
        RAISE EXCEPTION 'Lo que intentas reportar no es válido';
    END IF;

    IF p_reason IS NULL OR btrim(p_reason) = '' THEN
        RAISE EXCEPTION 'Selecciona un motivo';
    END IF;

    IF (p_target_type = 'Misión' AND p_reason NOT IN
            ('Información falsa', 'Estafa o fraude', 'Actividad peligrosa', 'Contenido inapropiado', 'Otro'))
       OR (p_target_type = 'Usuario' AND p_reason NOT IN
            ('Conducta irrespetuosa', 'Acoso', 'Suplantación', 'Comportamiento peligroso', 'Otro')) THEN
        RAISE EXCEPTION 'Selecciona un motivo';
    END IF;

    IF p_reason = 'Otro' AND (v_details IS NULL OR char_length(v_details) < 10) THEN
        RAISE EXCEPTION 'Describe el motivo (mínimo 10 caracteres)';
    END IF;

    IF v_details IS NOT NULL AND char_length(v_details) > 500 THEN
        RAISE EXCEPTION 'La descripción no puede superar 500 caracteres';
    END IF;

    IF p_target_type = 'Usuario' THEN
        IF p_target_id = v_uid THEN
            RAISE EXCEPTION 'No puedes reportarte a ti mismo';
        END IF;
        IF NOT EXISTS (SELECT 1 FROM public.profiles AS p WHERE p.id = p_target_id) THEN
            RAISE EXCEPTION 'Lo que intentas reportar ya no está disponible';
        END IF;
    ELSE
        IF NOT EXISTS (SELECT 1 FROM public.missions AS m WHERE m.id = p_target_id) THEN
            RAISE EXCEPTION 'Lo que intentas reportar ya no está disponible';
        END IF;
        IF EXISTS (SELECT 1 FROM public.missions AS m WHERE m.id = p_target_id AND m.publisher_id = v_uid) THEN
            RAISE EXCEPTION 'No puedes reportar tu propia misión';
        END IF;
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.moderation_reports AS r
        WHERE r.reporter_id = v_uid
          AND r.target_type = p_target_type
          AND r.target_id = p_target_id::text
          AND r.status IN ('Pendiente', 'En revisión')
    ) THEN
        RAISE EXCEPTION 'Ya tienes un reporte abierto sobre esto';
    END IF;

    v_priority := CASE
        WHEN p_reason IN ('Actividad peligrosa', 'Comportamiento peligroso', 'Acoso') THEN 'Alta'
        ELSE 'Media'
    END;

    INSERT INTO public.moderation_reports (reporter_id, target_type, target_id, reason, details, priority, status)
    VALUES (v_uid, p_target_type, p_target_id::text, p_reason, v_details, v_priority, 'Pendiente')
    RETURNING id INTO v_id;

    RETURN v_id;
END;
$submit$;

COMMENT ON FUNCTION public.submit_moderation_report(text, uuid, text, text)
IS 'HU-098/HU-099: registra un reporte de misión o usuario con las reglas de negocio en el servidor';

REVOKE ALL ON FUNCTION public.submit_moderation_report(text, uuid, text, text)
FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.submit_moderation_report(text, uuid, text, text)
TO authenticated;

DO $permissions$
BEGIN
    IF has_function_privilege('anon', 'public.submit_moderation_report(text,uuid,text,text)', 'EXECUTE') THEN
        RAISE EXCEPTION 'HU-098: anon conserva permiso efectivo de ejecutar la función';
    END IF;
END;
$permissions$;

NOTIFY pgrst, 'reload schema';

COMMIT;
