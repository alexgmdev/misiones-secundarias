-- Historial de sanciones visible únicamente para moderadores.
-- El servicio administrativo registra sanciones; la app móvil solo las consulta.
CREATE TABLE IF NOT EXISTS public.moderation_sanctions (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    user_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE NOT NULL,
    moderator_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    source_report_id UUID REFERENCES public.moderation_reports(id) ON DELETE SET NULL,
    sanction_type TEXT NOT NULL,
    reason TEXT NOT NULL CONSTRAINT sanction_reason_not_empty CHECK (char_length(btrim(reason)) >= 1),
    status TEXT DEFAULT 'Activa' NOT NULL CHECK (status IN ('Activa', 'Cumplida', 'Expirada', 'Revocada')),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS moderation_sanctions_user_created_idx
    ON public.moderation_sanctions (user_id, created_at DESC);

ALTER TABLE public.moderation_sanctions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Moderators read sanctions" ON public.moderation_sanctions;
CREATE POLICY "Moderators read sanctions" ON public.moderation_sanctions
    FOR SELECT TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'moderator'
        )
    );

REVOKE ALL ON public.moderation_sanctions FROM anon, authenticated;
GRANT SELECT ON public.moderation_sanctions TO authenticated;
