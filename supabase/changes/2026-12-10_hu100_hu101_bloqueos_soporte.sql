-- HU-100: BLOQUEO DE USUARIOS
-- HU-101: BUZON DE QUEJAS Y RECLAMOS

CREATE TABLE IF NOT EXISTS public.user_blocks (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    blocker_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    blocked_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT user_blocks_no_self_block CHECK (blocker_id <> blocked_id),
    CONSTRAINT user_blocks_unique_pair UNIQUE (blocker_id, blocked_id)
);

ALTER TABLE public.user_blocks ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS user_blocks_select_own ON public.user_blocks;

CREATE POLICY user_blocks_select_own
ON public.user_blocks
FOR SELECT
TO authenticated
USING (blocker_id = auth.uid());

-- La app lee la lista de bloqueados propia; la politica RLS limita las filas.
GRANT SELECT ON public.user_blocks TO authenticated;

CREATE OR REPLACE FUNCTION public.block_user(p_blocked_user_id UUID)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Debes iniciar sesion.';
    END IF;

    IF p_blocked_user_id IS NULL OR p_blocked_user_id = auth.uid() THEN
        RAISE EXCEPTION 'No puedes bloquear este usuario.';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM auth.users WHERE id = p_blocked_user_id
    ) THEN
        RAISE EXCEPTION 'El usuario no existe.';
    END IF;

    INSERT INTO public.user_blocks (blocker_id, blocked_id)
    VALUES (auth.uid(), p_blocked_user_id)
    ON CONFLICT (blocker_id, blocked_id) DO NOTHING;
END;
$$;

CREATE OR REPLACE FUNCTION public.unblock_user(p_blocked_user_id UUID)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Debes iniciar sesion.';
    END IF;

    DELETE FROM public.user_blocks
    WHERE blocker_id = auth.uid()
      AND blocked_id = p_blocked_user_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.is_user_blocked(p_user_id UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
    SELECT CASE
        WHEN auth.uid() IS NULL OR p_user_id IS NULL THEN FALSE
        ELSE EXISTS (
            SELECT 1
            FROM public.user_blocks b
            WHERE (b.blocker_id = auth.uid() AND b.blocked_id = p_user_id)
               OR (b.blocker_id = p_user_id AND b.blocked_id = auth.uid())
        )
    END;
$$;

GRANT EXECUTE ON FUNCTION public.block_user(UUID) TO authenticated;
GRANT EXECUTE ON FUNCTION public.unblock_user(UUID) TO authenticated;
GRANT EXECUTE ON FUNCTION public.is_user_blocked(UUID) TO authenticated;

-- HU-101: BUZON DE QUEJAS Y RECLAMOS

CREATE TABLE IF NOT EXISTS public.support_tickets (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    radicado TEXT NOT NULL UNIQUE,
    category TEXT NOT NULL CHECK (
        category IN (
            'Consulta',
            'Problema tecnico',
            'Queja',
            'Reclamo',
            'Sugerencia'
        )
    ),
    subject TEXT NOT NULL CHECK (char_length(subject) BETWEEN 5 AND 120),
    message TEXT NOT NULL CHECK (char_length(message) BETWEEN 10 AND 2000),
    status TEXT NOT NULL DEFAULT 'Recibido',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.support_tickets ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS support_tickets_select_own ON public.support_tickets;

CREATE POLICY support_tickets_select_own
ON public.support_tickets
FOR SELECT
TO authenticated
USING (user_id = auth.uid());

CREATE OR REPLACE FUNCTION public.submit_support_ticket(
    p_category TEXT,
    p_subject TEXT,
    p_message TEXT
)
RETURNS TEXT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_radicado TEXT;
    v_id BIGINT;
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Debes iniciar sesion.';
    END IF;

    IF p_category IS NULL OR p_category NOT IN (
        'Consulta',
        'Problema tecnico',
        'Queja',
        'Reclamo',
        'Sugerencia'
    ) THEN
        RAISE EXCEPTION 'Categoria no valida.';
    END IF;

    IF p_subject IS NULL OR char_length(trim(p_subject)) NOT BETWEEN 5 AND 120 THEN
        RAISE EXCEPTION 'El asunto debe tener entre 5 y 120 caracteres.';
    END IF;

    IF p_message IS NULL OR char_length(trim(p_message)) NOT BETWEEN 10 AND 2000 THEN
        RAISE EXCEPTION 'El mensaje debe tener entre 10 y 2000 caracteres.';
    END IF;

    INSERT INTO public.support_tickets (
        user_id, radicado, category, subject, message
    )
    VALUES (
        auth.uid(),
        'PENDIENTE-' || gen_random_uuid()::TEXT,
        p_category,
        trim(p_subject),
        trim(p_message)
    )
    RETURNING id INTO v_id;

    v_radicado := 'QR-' ||
        to_char(NOW(), 'YYYYMMDD') || '-' ||
        lpad(v_id::TEXT, 6, '0');

    UPDATE public.support_tickets
    SET radicado = v_radicado
    WHERE id = v_id;

    RETURN v_radicado;
END;
$$;

GRANT EXECUTE ON FUNCTION public.submit_support_ticket(TEXT, TEXT, TEXT)
TO authenticated;
