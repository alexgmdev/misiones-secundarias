-- HU-071 | Reversión manual con aprobación. Conserva todas las reflexiones.
-- Retirar esta política devuelve el control de INSERT al régimen previo:
-- una postulación aceptada basta sin acreditar. Coordinar con el cliente.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $rollback$
DECLARE
    lookup_function regprocedure := to_regprocedure('public.has_mission_participation_verification(uuid)');
    policy_exists boolean;
BEGIN
    SELECT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public'
          AND tablename = 'mission_logbooks'
          AND policyname = 'hu071_require_verified_participation'
    ) INTO policy_exists;

    IF lookup_function IS NULL AND NOT policy_exists THEN
        RETURN;
    END IF;

    IF lookup_function IS NULL
       OR NOT policy_exists
       OR obj_description(lookup_function::oid, 'pg_proc')
          IS DISTINCT FROM 'HU-071: consulta de acreditación propia por misión' THEN
        RAISE EXCEPTION 'HU-071: estado inesperado; revisar antes de revertir';
    END IF;

    DROP POLICY hu071_require_verified_participation ON public.mission_logbooks;
    -- Sin CASCADE. Si otra HU depende de la función, fallará toda la transacción.
    DROP FUNCTION public.has_mission_participation_verification(uuid);
END;
$rollback$;

COMMIT;
