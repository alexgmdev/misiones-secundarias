-- HU-057: estado de ánimo de los solucionadores en misiones en ejecución.
-- Aplicar en coordinación con el Líder Técnico. Idempotente: se puede ejecutar más de una vez.
-- La llave primaria es propia a propósito: si fuera (mission_id, solver_id), PostgREST vería
-- una relación muchos a muchos entre missions y profiles y fallaría `missions.select(profiles(...))`.
CREATE TABLE IF NOT EXISTS public.mission_moods (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    mission_id UUID REFERENCES public.missions(id) ON DELETE CASCADE NOT NULL,
    solver_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE NOT NULL,
    is_satisfied BOOLEAN DEFAULT true NOT NULL,
    CONSTRAINT mission_moods_one_per_solver UNIQUE (mission_id, solver_id)
);

-- Corrige las bases donde la tabla ya se creó con la llave primaria compuesta.
DO $migration$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                    WHERE table_schema = 'public' AND table_name = 'mission_moods' AND column_name = 'id') THEN
        ALTER TABLE public.mission_moods DROP CONSTRAINT mission_moods_pkey;
        ALTER TABLE public.mission_moods ADD COLUMN id UUID DEFAULT gen_random_uuid() PRIMARY KEY;
        ALTER TABLE public.mission_moods
            ADD CONSTRAINT mission_moods_one_per_solver UNIQUE (mission_id, solver_id);
    END IF;
END
$migration$;

ALTER TABLE public.mission_moods ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Publishers read mission moods" ON public.mission_moods;
CREATE POLICY "Publishers read mission moods" ON public.mission_moods FOR SELECT TO authenticated
    USING (auth.uid() IN (SELECT publisher_id FROM public.missions WHERE id = mission_id));

DROP POLICY IF EXISTS "Solvers read own mood" ON public.mission_moods;
CREATE POLICY "Solvers read own mood" ON public.mission_moods FOR SELECT TO authenticated
    USING (auth.uid() = solver_id);

DROP POLICY IF EXISTS "Accepted solvers report mood" ON public.mission_moods;
CREATE POLICY "Accepted solvers report mood" ON public.mission_moods FOR INSERT TO authenticated
    WITH CHECK (auth.uid() = solver_id AND EXISTS (
        SELECT 1 FROM public.applications a JOIN public.missions m ON m.id = a.mission_id
         WHERE a.mission_id = mission_moods.mission_id AND a.solver_id = auth.uid()
           AND a.status = 'Aceptado' AND m.status = 'En progreso'));

DROP POLICY IF EXISTS "Accepted solvers update mood" ON public.mission_moods;
CREATE POLICY "Accepted solvers update mood" ON public.mission_moods FOR UPDATE TO authenticated
    USING (auth.uid() = solver_id)
    WITH CHECK (auth.uid() = solver_id AND EXISTS (
        SELECT 1 FROM public.applications a JOIN public.missions m ON m.id = a.mission_id
         WHERE a.mission_id = mission_moods.mission_id AND a.solver_id = auth.uid()
           AND a.status = 'Aceptado' AND m.status = 'En progreso'));

GRANT SELECT, INSERT ON public.mission_moods TO authenticated;
GRANT UPDATE (is_satisfied) ON public.mission_moods TO authenticated;
NOTIFY pgrst, 'reload schema';

-- Reversa (solo si es necesario):
-- DROP TABLE IF EXISTS public.mission_moods;
