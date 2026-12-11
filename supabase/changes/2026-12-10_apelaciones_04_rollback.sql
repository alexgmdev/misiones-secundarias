-- HU-102, 107, 112 y 113 | Reversión manual con aprobación. Retira las tres funciones nuevas y restaura
-- submit_account_appeal() de HU-111. No deshace apelaciones ya resueltas.
BEGIN;
SET LOCAL lock_timeout = '5s';

DROP FUNCTION IF EXISTS public.get_account_appeals();
DROP FUNCTION IF EXISTS public.resolve_account_appeal(UUID, BOOLEAN, TEXT);
DROP FUNCTION IF EXISTS public.get_my_account_appeal();

CREATE OR REPLACE FUNCTION public.submit_account_appeal(p_reason TEXT)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_reason TEXT := btrim(coalesce(p_reason, ''));
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Debes iniciar sesión para apelar.' USING ERRCODE = '42501';
    END IF;
    IF char_length(v_reason) NOT BETWEEN 10 AND 2000 THEN
        RAISE EXCEPTION 'La apelación debe contener entre 10 y 2.000 caracteres.' USING ERRCODE = '22023';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.account_suspensions WHERE user_id = auth.uid()) THEN
        RAISE EXCEPTION 'Solo una cuenta suspendida puede presentar esta apelación.' USING ERRCODE = '42501';
    END IF;
    IF EXISTS (
        SELECT 1 FROM public.user_appeals
         WHERE user_id = auth.uid() AND status IN ('Pendiente', 'En revisión')
    ) THEN
        RAISE EXCEPTION 'Ya existe una apelación pendiente de revisión.' USING ERRCODE = '22023';
    END IF;
    INSERT INTO public.user_appeals (user_id, reason) VALUES (auth.uid(), v_reason);
    RETURN TRUE;
END;
$$;
REVOKE ALL ON FUNCTION public.submit_account_appeal(TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.submit_account_appeal(TEXT) TO authenticated;

COMMIT;
