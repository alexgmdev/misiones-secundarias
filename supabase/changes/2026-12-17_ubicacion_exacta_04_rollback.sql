-- HU-031 | 04 Reversión segura del acceso del solucionador.
-- Conserva la copia privada, la proyección pública y la edición de borradores.
-- Restaurar las columnas originales en missions expondría de nuevo los datos
-- exactos por las rutas confirmadas en 01. Este script no los restaura.
-- La APK con HU-031 dejará de obtener ubicación exacta hasta reactivar el RPC.
BEGIN;
SET LOCAL lock_timeout = '5s';

REVOKE EXECUTE ON FUNCTION public.get_mission_exact_location(uuid) FROM PUBLIC, anon, authenticated;

NOTIFY pgrst, 'reload schema';
COMMIT;

-- Para reactivar con autorización, después de revisar 03:
-- GRANT EXECUTE ON FUNCTION public.get_mission_exact_location(uuid) TO authenticated;
-- NOTIFY pgrst, 'reload schema';
