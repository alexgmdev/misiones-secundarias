-- HU-058 (y HU-059): señales de progreso que los solucionadores envían al publicador.
-- Aplicar en coordinación con el Líder Técnico. Idempotente: se puede ejecutar más de una vez.
-- La llave primaria es propia para que PostgREST no infiera otra relación entre missions y profiles.
CREATE TABLE IF NOT EXISTS public.mission_progress_signals (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    mission_id UUID REFERENCES public.missions(id) ON DELETE CASCADE NOT NULL,
    solver_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE NOT NULL,
    kind TEXT NOT NULL CHECK (kind IN ('positivo', 'negativo')),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);
CREATE INDEX IF NOT EXISTS mission_progress_signals_mission_idx
    ON public.mission_progress_signals (mission_id, created_at DESC);

ALTER TABLE public.mission_progress_signals ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Publishers read progress signals" ON public.mission_progress_signals;
CREATE POLICY "Publishers read progress signals" ON public.mission_progress_signals FOR SELECT TO authenticated
    USING (auth.uid() IN (SELECT publisher_id FROM public.missions WHERE id = mission_id));

DROP POLICY IF EXISTS "Accepted solvers send progress signals" ON public.mission_progress_signals;
CREATE POLICY "Accepted solvers send progress signals" ON public.mission_progress_signals
    FOR INSERT TO authenticated
    WITH CHECK (auth.uid() = solver_id AND EXISTS (
        SELECT 1 FROM public.applications a JOIN public.missions m ON m.id = a.mission_id
         WHERE a.mission_id = mission_progress_signals.mission_id AND a.solver_id = auth.uid()
           AND a.status = 'Aceptado' AND m.status = 'En progreso'));

GRANT SELECT ON public.mission_progress_signals TO authenticated;
GRANT INSERT (mission_id, solver_id, kind) ON public.mission_progress_signals TO authenticated;
NOTIFY pgrst, 'reload schema';

-- Reversa (solo si es necesario):
-- DROP TABLE IF EXISTS public.mission_progress_signals;
