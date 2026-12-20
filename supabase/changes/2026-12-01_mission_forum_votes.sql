CREATE TABLE IF NOT EXISTS public.mission_forum_proposals (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    mission_id UUID NOT NULL
        REFERENCES public.missions(id) ON DELETE CASCADE,
    author_id UUID NOT NULL
        REFERENCES public.profiles(id) ON DELETE CASCADE,
    title TEXT NOT NULL
        CHECK (char_length(trim(title)) BETWEEN 5 AND 120),
    description TEXT NOT NULL
        CHECK (char_length(trim(description)) BETWEEN 10 AND 1000),
    option_for TEXT NOT NULL
        CHECK (char_length(trim(option_for)) BETWEEN 1 AND 80),
    option_against TEXT NOT NULL
        CHECK (char_length(trim(option_against)) BETWEEN 1 AND 80),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.mission_forum_votes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    proposal_id UUID NOT NULL
        REFERENCES public.mission_forum_proposals(id) ON DELETE CASCADE,
    voter_id UUID NOT NULL
        REFERENCES public.profiles(id) ON DELETE CASCADE,
    vote_for BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT unique_vote_per_proposal UNIQUE (proposal_id, voter_id)
);

CREATE INDEX IF NOT EXISTS idx_forum_proposals_mission
ON public.mission_forum_proposals (mission_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_forum_votes_proposal
ON public.mission_forum_votes (proposal_id);

ALTER TABLE public.mission_forum_proposals ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.mission_forum_votes ENABLE ROW LEVEL SECURITY;

GRANT SELECT, INSERT ON public.mission_forum_proposals TO authenticated;
GRANT SELECT, INSERT ON public.mission_forum_votes TO authenticated;

DROP POLICY IF EXISTS "Participants read forum proposals"
ON public.mission_forum_proposals;

CREATE POLICY "Participants read forum proposals"
ON public.mission_forum_proposals
FOR SELECT TO authenticated
USING (
    EXISTS (
        SELECT 1 FROM public.missions m
        WHERE m.id = mission_forum_proposals.mission_id
          AND m.publisher_id = auth.uid()
    )
    OR EXISTS (
        SELECT 1 FROM public.applications a
        WHERE a.mission_id = mission_forum_proposals.mission_id
          AND a.solver_id = auth.uid()
          AND a.status IN ('Postulado', 'Aceptado')
    )
);

DROP POLICY IF EXISTS "Publishers create forum proposals"
ON public.mission_forum_proposals;

CREATE POLICY "Publishers create forum proposals"
ON public.mission_forum_proposals
FOR INSERT TO authenticated
WITH CHECK (
    author_id = auth.uid()
    AND EXISTS (
        SELECT 1 FROM public.missions m
        WHERE m.id = mission_forum_proposals.mission_id
          AND m.publisher_id = auth.uid()
    )
);

DROP POLICY IF EXISTS "Participants read forum votes"
ON public.mission_forum_votes;

CREATE POLICY "Participants read forum votes"
ON public.mission_forum_votes
FOR SELECT TO authenticated
USING (
    EXISTS (
        SELECT 1
        FROM public.mission_forum_proposals p
        WHERE p.id = mission_forum_votes.proposal_id
    )
);

DROP POLICY IF EXISTS "Participants vote once"
ON public.mission_forum_votes;

CREATE POLICY "Participants vote once"
ON public.mission_forum_votes
FOR INSERT TO authenticated
WITH CHECK (
    voter_id = auth.uid()
    AND EXISTS (
        SELECT 1
        FROM public.mission_forum_proposals p
        WHERE p.id = mission_forum_votes.proposal_id
          AND (
              EXISTS (
                  SELECT 1 FROM public.missions m
                  WHERE m.id = p.mission_id
                    AND m.publisher_id = auth.uid()
              )
              OR EXISTS (
                  SELECT 1 FROM public.applications a
                  WHERE a.mission_id = p.mission_id
                    AND a.solver_id = auth.uid()
                    AND a.status IN ('Postulado', 'Aceptado')
              )
          )
    )
);
