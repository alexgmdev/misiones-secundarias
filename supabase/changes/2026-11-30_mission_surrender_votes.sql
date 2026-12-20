-- HU-063: votos de rendición anticipada y cierre de la votación.
-- Requiere 2026-11-30_mission_surrender_requests.sql. Aplicar en coordinación con el Líder Técnico.
-- Idempotente: se puede ejecutar más de una vez.
CREATE TABLE IF NOT EXISTS public.mission_surrender_votes (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    request_id UUID REFERENCES public.mission_surrender_requests(id) ON DELETE CASCADE NOT NULL,
    solver_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE NOT NULL,
    approves BOOLEAN NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL,
    CONSTRAINT mission_surrender_one_vote_per_solver UNIQUE (request_id, solver_id)
);

ALTER TABLE public.mission_surrender_votes ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Read surrender votes" ON public.mission_surrender_votes;
CREATE POLICY "Read surrender votes" ON public.mission_surrender_votes FOR SELECT TO authenticated
    USING (
        auth.uid() = solver_id
        OR EXISTS (SELECT 1 FROM public.mission_surrender_requests r JOIN public.missions m ON m.id = r.mission_id
                    WHERE r.id = mission_surrender_votes.request_id AND m.publisher_id = auth.uid()));

DROP POLICY IF EXISTS "Accepted solvers vote surrender" ON public.mission_surrender_votes;
CREATE POLICY "Accepted solvers vote surrender" ON public.mission_surrender_votes FOR INSERT TO authenticated
    WITH CHECK (auth.uid() = solver_id AND EXISTS (
        SELECT 1 FROM public.mission_surrender_requests r
          JOIN public.missions m ON m.id = r.mission_id
          JOIN public.applications a ON a.mission_id = r.mission_id
         WHERE r.id = mission_surrender_votes.request_id AND r.status = 'abierta' AND m.status = 'En progreso'
           AND a.solver_id = auth.uid() AND a.status = 'Aceptado'));

-- Cuenta los votos y resuelve la votación: con el 70% la misión queda cancelada y,
-- cuando ese porcentaje ya es imposible, la solicitud se rechaza.
CREATE OR REPLACE FUNCTION public.resolve_mission_surrender()
RETURNS TRIGGER LANGUAGE plpgsql SECURITY DEFINER SET search_path = '' AS $resolve$
DECLARE
    target_mission UUID;
    solvers INTEGER;
    approvals INTEGER;
    rejections INTEGER;
    needed INTEGER;
BEGIN
    -- El bloqueo evita que dos votos simultáneos cuenten por separado.
    SELECT r.mission_id INTO target_mission FROM public.mission_surrender_requests r
     WHERE r.id = NEW.request_id AND r.status = 'abierta' FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'La votación ya está cerrada.';
    END IF;

    SELECT count(*), count(*) FILTER (WHERE v.approves), count(*) FILTER (WHERE NOT v.approves)
      INTO solvers, approvals, rejections
      FROM public.applications a
      LEFT JOIN public.mission_surrender_votes v ON v.request_id = NEW.request_id AND v.solver_id = a.solver_id
     WHERE a.mission_id = target_mission AND a.status = 'Aceptado';

    needed := (solvers * 70 + 99) / 100;

    IF approvals >= needed THEN
        UPDATE public.missions SET status = 'Cancelada' WHERE id = target_mission AND status = 'En progreso';
        UPDATE public.mission_surrender_requests SET status = 'aprobada' WHERE id = NEW.request_id;
    ELSIF solvers - rejections < needed THEN
        UPDATE public.mission_surrender_requests SET status = 'rechazada' WHERE id = NEW.request_id;
    END IF;
    RETURN NULL;
END
$resolve$;

REVOKE ALL ON FUNCTION public.resolve_mission_surrender() FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS mission_surrender_votes_resolve ON public.mission_surrender_votes;
CREATE TRIGGER mission_surrender_votes_resolve AFTER INSERT ON public.mission_surrender_votes
    FOR EACH ROW EXECUTE FUNCTION public.resolve_mission_surrender();

GRANT SELECT ON public.mission_surrender_votes TO authenticated;
GRANT INSERT (request_id, solver_id, approves) ON public.mission_surrender_votes TO authenticated;
NOTIFY pgrst, 'reload schema';

-- Reversa (solo si es necesario):
-- DROP TABLE IF EXISTS public.mission_surrender_votes;
-- DROP FUNCTION IF EXISTS public.resolve_mission_surrender();
