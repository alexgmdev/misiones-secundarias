CREATE TABLE IF NOT EXISTS public.mission_forum_replies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id UUID NOT NULL
        REFERENCES public.mission_forum_questions(id) ON DELETE CASCADE,
    author_id UUID NOT NULL
        REFERENCES public.profiles(id) ON DELETE CASCADE,
    content TEXT NOT NULL
        CHECK (char_length(trim(content)) BETWEEN 1 AND 2000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_forum_replies_question_created
ON public.mission_forum_replies (question_id, created_at ASC);

ALTER TABLE public.mission_forum_replies ENABLE ROW LEVEL SECURITY;

GRANT SELECT, INSERT ON public.mission_forum_replies TO authenticated;

DROP POLICY IF EXISTS "Participants read forum replies"
ON public.mission_forum_replies;

CREATE POLICY "Participants read forum replies"
ON public.mission_forum_replies
FOR SELECT TO authenticated
USING (
    EXISTS (
        SELECT 1
        FROM public.mission_forum_questions q
        WHERE q.id = mission_forum_replies.question_id
    )
);

DROP POLICY IF EXISTS "Participants create forum replies"
ON public.mission_forum_replies;

CREATE POLICY "Participants create forum replies"
ON public.mission_forum_replies
FOR INSERT TO authenticated
WITH CHECK (
    author_id = auth.uid()
    AND EXISTS (
        SELECT 1
        FROM public.mission_forum_questions q
        WHERE q.id = mission_forum_replies.question_id
    )
);

CREATE OR REPLACE FUNCTION public.update_forum_question_interaction()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    UPDATE public.mission_forum_questions
    SET last_interaction_at = NEW.created_at
    WHERE id = NEW.question_id;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_forum_reply_interaction
ON public.mission_forum_replies;

CREATE TRIGGER trg_forum_reply_interaction
AFTER INSERT ON public.mission_forum_replies
FOR EACH ROW
EXECUTE FUNCTION public.update_forum_question_interaction();
