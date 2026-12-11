-- HU-102, 107, 112 y 113 | Verificación posterior (solo lectura). Las tres columnas deben ser true.
SELECT
    to_regprocedure('public.get_account_appeals()') IS NOT NULL
    AND to_regprocedure('public.resolve_account_appeal(uuid,boolean,text)') IS NOT NULL
    AND to_regprocedure('public.get_my_account_appeal()') IS NOT NULL AS funciones_creadas,
    NOT has_function_privilege('anon', 'public.resolve_account_appeal(uuid,boolean,text)', 'EXECUTE')
    AND NOT has_function_privilege('anon', 'public.get_account_appeals()', 'EXECUTE') AS anonimo_sin_acceso,
    (SELECT prosrc LIKE '%suspensión es definitiva%' FROM pg_proc
      WHERE oid = 'public.submit_account_appeal(text)'::regprocedure) AS rechazo_definitivo;
