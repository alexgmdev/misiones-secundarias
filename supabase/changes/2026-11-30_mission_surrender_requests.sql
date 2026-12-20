-- HU-062: solicitudes de rendición anticipada de misiones en ejecución.
-- Aplicar en coordinación con el Líder Técnico. Idempotente: se puede ejecutar más de una vez.
CREATE TABLE IF NOT EXISTS public.mission_surrender_requests (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    mission_id UUID REFERENCES public.missions(id) ON DELETE CASCADE NOT NULL,
    status TEXT DEFAULT 'abierta' NOT NULL CHECK (status IN ('abierta', 'aprobada', 'rechazada')),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);
-- Solo puede haber una votación abierta por misión.
CREATE UNIQUE INDEX IF NOT EXISTS mission_surrender_one_open_idx
    ON public.mission_surrender_requests (mission_id) WHERE status = 'abierta';

ALTER TABLE public.mission_surrender_requests ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Participants read surrender requests" ON public.mission_surrender_requests;
CREATE POLICY "Participants read surrender requests" ON public.mission_surrender_requests
    FOR SELECT TO authenticated
    USING (
        auth.uid() IN (SELECT publisher_id FROM public.missions WHERE id = mission_id)
        OR EXISTS (SELECT 1 FROM public.applications a
                    WHERE a.mission_id = mission_surrender_requests.mission_id
                      AND a.solver_id = auth.uid() AND a.status = 'Aceptado'));

DROP POLICY IF EXISTS "Publishers request surrender" ON public.mission_surrender_requests;
CREATE POLICY "Publishers request surrender" ON public.mission_surrender_requests
    FOR INSERT TO authenticated
    WITH CHECK (EXISTS (
        SELECT 1 FROM public.missions m
         WHERE m.id = mission_surrender_requests.mission_id AND m.publisher_id = auth.uid()
           AND m.status = 'En progreso'));

-- El cliente solo indica la misión: el estado y la fecha los fija la base de datos.
GRANT SELECT ON public.mission_surrender_requests TO authenticated;
GRANT INSERT (mission_id) ON public.mission_surrender_requests TO authenticated;
NOTIFY pgrst, 'reload schema';

-- Reversa (solo si es necesario):
-- DROP TABLE IF EXISTS public.mission_surrender_requests;
