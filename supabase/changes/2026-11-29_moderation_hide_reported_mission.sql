-- Ocultamiento preventivo reversible de misiones reportadas.
ALTER TABLE public.missions
    ADD COLUMN IF NOT EXISTS moderation_hidden BOOLEAN DEFAULT false NOT NULL;

COMMENT ON COLUMN public.missions.moderation_hidden IS
    'Ocultamiento preventivo aplicado por moderación; no modifica el estado operativo de la misión.';

DROP POLICY IF EXISTS "Published missions viewable" ON public.missions;
CREATE POLICY "Published missions viewable" ON public.missions FOR SELECT
    USING (
        status NOT IN ('Borrador', 'Suspendida')
        AND (NOT moderation_hidden OR auth.uid() = publisher_id)
    );

-- El moderador puede recuperar la misión oculta para auditarla; los usuarios
-- públicos no reciben la fila por la política RLS anterior.
CREATE OR REPLACE VIEW public.public_missions
    WITH (security_invoker = true) AS
SELECT id,
       publisher_id,
       title,
       description,
       category,
       requirements,
       meeting_point,
       modality,
       date_time,
       max_participants,
       status,
       created_at,
       ST_AsText(ST_SnapToGrid(location::geometry, 0.01)) AS location,
       reward,
       moderation_hidden
FROM public.missions
WHERE status <> 'Suspendida';

GRANT SELECT ON public.public_missions TO anon, authenticated;

-- Mantiene el permiso de los flujos existentes y evita actualizar la marca
-- de moderación directamente desde una sesión de usuario.
REVOKE UPDATE ON public.missions FROM anon, authenticated;
GRANT UPDATE (status, title, description, requirements, category, reward)
    ON public.missions TO authenticated;

CREATE OR REPLACE FUNCTION public.set_reported_mission_hidden(p_report_id UUID, p_hidden BOOLEAN)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_role TEXT;
    v_target_id TEXT;
    v_report_status TEXT;
    v_hidden BOOLEAN;
BEGIN
    SELECT role INTO v_role FROM public.profiles WHERE id = auth.uid();
    IF v_role IS DISTINCT FROM 'moderator' THEN
        RAISE EXCEPTION 'Solo un moderador puede ocultar misiones reportadas.' USING ERRCODE = '42501';
    END IF;

    SELECT target_id, status INTO v_target_id, v_report_status
      FROM public.moderation_reports
     WHERE id = p_report_id AND target_type = 'Misión';
    IF NOT FOUND THEN
        RAISE EXCEPTION 'No se encontró un reporte de misión válido.' USING ERRCODE = 'P0002';
    END IF;
    IF p_hidden AND v_report_status NOT IN ('Pendiente', 'En revisión') THEN
        RAISE EXCEPTION 'Solo se pueden ocultar misiones con reportes activos.' USING ERRCODE = '22023';
    END IF;
    IF v_target_id !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' THEN
        RAISE EXCEPTION 'El reporte no contiene un identificador de misión válido.' USING ERRCODE = '22023';
    END IF;

    UPDATE public.missions SET moderation_hidden = p_hidden
     WHERE id = v_target_id::UUID
     RETURNING moderation_hidden INTO v_hidden;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'La misión reportada ya no existe.' USING ERRCODE = 'P0002';
    END IF;
    RETURN v_hidden;
END;
$$;

REVOKE ALL ON FUNCTION public.set_reported_mission_hidden(UUID, BOOLEAN) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.set_reported_mission_hidden(UUID, BOOLEAN) TO authenticated;

NOTIFY pgrst, 'reload schema';
