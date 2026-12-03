CREATE TABLE IF NOT EXISTS public.mission_forum_questions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    mission_id UUID NOT NULL REFERENCES public.missions(id) ON DELETE CASCADE,
    author_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    title TEXT NOT NULL CHECK (char_length(trim(title)) BETWEEN 5 AND 120),
    content TEXT NOT NULL CHECK (char_length(trim(content)) BETWEEN 10 AND 2000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_interaction_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_forum_questions_mission_interaction
ON public.mission_forum_questions (mission_id, last_interaction_at DESC);

ALTER TABLE public.mission_forum_questions ENABLE ROW LEVEL SECURITY;

GRANT SELECT, INSERT ON public.mission_forum_questions TO authenticated;

DROP POLICY IF EXISTS "Mission participants read forum questions"
ON public.mission_forum_questions;

CREATE POLICY "Mission participants read forum questions"
ON public.mission_forum_questions
FOR SELECT TO authenticated
USING (
    EXISTS (
        SELECT 1
        FROM public.missions m
        WHERE m.id = mission_forum_questions.mission_id
          AND m.publisher_id = auth.uid()
    )
    OR EXISTS (
        SELECT 1
        FROM public.applications a
        WHERE a.mission_id = mission_forum_questions.mission_id
          AND a.solver_id = auth.uid()
          AND a.status IN ('Postulado', 'Aceptado')
    )
);

DROP POLICY IF EXISTS "Mission participants create forum questions"
ON public.mission_forum_questions;

CREATE POLICY "Mission participants create forum questions"
ON public.mission_forum_questions
FOR INSERT TO authenticated
WITH CHECK (
    author_id = auth.uid()
    AND (
        EXISTS (
            SELECT 1
            FROM public.missions m
            WHERE m.id = mission_forum_questions.mission_id
              AND m.publisher_id = auth.uid()
        )
        OR EXISTS (
            SELECT 1
            FROM public.applications a
            WHERE a.mission_id = mission_forum_questions.mission_id
              AND a.solver_id = auth.uid()
              AND a.status IN ('Postulado', 'Aceptado')
        )
    )
);

