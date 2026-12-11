# Diseño

- **Sin tablas nuevas.** `user_appeals` ya tiene `status`, `response`, `reviewer_id` y `reviewed_at`.
- **Caso de suspensión:** una apelación pertenece a la suspensión actual si `created_at >= account_suspensions.suspended_at`.
- **RPC (SECURITY DEFINER):**
  - `get_account_appeals()`: solo moderador activo; excluye cuentas desactivadas.
  - `resolve_account_appeal(id, approve, response)`: solo moderador activo; transacción única.
  - `get_my_account_appeal()`: la apelación del caso actual del usuario autenticado (funciona estando suspendido).
  - `submit_account_appeal(reason)`: se redefine para rechazar si ya hay una "Rechazada" en el caso actual.
- **App:** `AppealRepository` (moderador); `AccountAccessRepository.getMyAppeal()` (usuario). Errores de negocio mapeados; nunca se muestra el texto técnico.
