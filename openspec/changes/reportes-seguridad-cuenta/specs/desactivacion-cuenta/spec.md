# Especificación desactivacion-cuenta (HU-012)

## Purpose
Permitir la desactivación lógica de una cuenta, ya sea por decisión del propio usuario desde Ajustes o por un moderador tras revisar un reporte, conservando el historial anonimizado e invalidando el acceso de inmediato.

## Supuestos
- Sin Edge Function ni baneo en Auth (D11): tabla `account_deactivations(user_id PK, deactivated_at)`; `is_active_account()` también exige que no exista desactivación, por lo que las políticas restrictivas `active_account_required_*` cortan el acceso aunque el token siga vigente.
- `get_my_account_status()` devuelve `'Desactivada'`; en la app `AccountStatus { ACTIVA, SUSPENDIDA, DESACTIVADA }`. `GetMyAccountStatusUseCase` conserva su contrato `Boolean` (`true` solo para `Suspendida`).
- Lógica SQL común `deactivate_account_internal(p_user_id)` (sin grant a clientes), expuesta por `deactivate_my_account()` y `moderator_deactivate_account(p_report_id, p_reason)` (D12).
- Anonimización: `profiles.full_name = 'Usuario eliminado'`, `nickname`, `description`, `avatar_id` y `photo_url` en nulo; teléfono borrado de `profile_private`. Misiones, postulaciones, bitácoras y reportes se conservan.
- La contraseña actual se valida con la reautenticación de HU-010 (`signIn(currentUserEmail(), actual)`).
- La reactivación queda fuera de alcance.

## Requirements

### Requirement: Opción en Ajustes
Ajustes MUST mostrar en la sección "Cuenta" la opción "Eliminar / Desactivar cuenta" (color de alerta), separada de "Cerrar sesión".

#### Scenario: Opción visible
- GIVEN un usuario con sesión activa en Ajustes
- WHEN se muestra la pantalla
- THEN ve la opción "Eliminar / Desactivar cuenta"

### Requirement: Advertencia y contraseña actual
Al presionar la opción el sistema MUST mostrar un diálogo con título "¿Desactivar tu cuenta?", el mensaje "Tu perfil se anonimizará y no podrás volver a ingresar con esta cuenta. Tu historial se conserva de forma anónima. Esta acción no se puede deshacer.", un campo "Contraseña actual" con Mostrar/Ocultar y los botones "Desactivar cuenta" y "Cancelar". La contraseña MUST ser obligatoria.

#### Scenario: Cancelar
- GIVEN el diálogo de desactivación abierto
- WHEN presiona "Cancelar"
- THEN el diálogo se cierra, no se llama al backend y la cuenta sigue activa

#### Scenario: Contraseña vacía
- GIVEN el diálogo con la contraseña vacía
- WHEN presiona "Desactivar cuenta"
- THEN muestra "Este campo es obligatorio" y no llama al backend

#### Scenario: Contraseña incorrecta
- GIVEN un usuario con contraseña "Actual123"
- WHEN ingresa "Otra12345" y presiona "Desactivar cuenta"
- THEN muestra "La contraseña actual es incorrecta" y la cuenta sigue activa

### Requirement: Bloqueo por misiones en progreso
El sistema MUST impedir la desactivación propia si el usuario tiene misiones publicadas `En progreso` o postulaciones `Aceptado` en misiones `En progreso`; la regla MUST validarse en el RPC.

#### Scenario: Misión activa
- GIVEN un usuario que publica una misión `En progreso`
- WHEN confirma la desactivación con la contraseña correcta
- THEN muestra "No puedes desactivar tu cuenta mientras tengas misiones en progreso" y nada cambia

#### Scenario: Participación activa
- GIVEN un solucionador `Aceptado` en una misión `En progreso`
- WHEN confirma la desactivación con la contraseña correcta
- THEN muestra "No puedes desactivar tu cuenta mientras tengas misiones en progreso"

### Requirement: Desactivación confirmada por el usuario
Con la contraseña correcta y sin misiones en progreso, el sistema MUST borrar la foto del bucket (si falla, continuar), MUST ejecutar `deactivate_my_account()` (registro + anonimización), MUST cerrar la sesión y MUST redirigir a Welcome mostrando "Tu cuenta fue desactivada".

#### Scenario: Confirmación de desactivación de cuenta
- GIVEN que el usuario presiona "Eliminar / Desactivar cuenta" en Ajustes
- WHEN el sistema muestra la advertencia y el usuario confirma la acción con su contraseña
- THEN la cuenta pasa a estado inactivo, la sesión se invalida y el usuario es redirigido a la pantalla de inicio con "Tu cuenta fue desactivada"

#### Scenario: Historial anonimizado
- GIVEN una cuenta desactivada que publicó misiones
- WHEN otro usuario consulta esas misiones o su perfil público
- THEN el autor aparece como "Usuario eliminado", sin apodo, foto ni descripción, y las misiones se conservan

#### Scenario: Fallo al borrar la foto
- GIVEN que el borrado de `{uid}/foto.jpg` falla
- WHEN el usuario confirma la desactivación
- THEN el proceso continúa y la cuenta queda desactivada con `photo_url` nulo

### Requirement: Acceso invalidado de inmediato
Una cuenta desactivada MUST perder el acceso a los datos protegidos por `active_account_required_*` aunque su token siga vigente, y `get_my_account_status()` MUST devolver `'Desactivada'`.

#### Scenario: Token vigente tras desactivar
- GIVEN una cuenta desactivada con un token aún vigente
- WHEN consulta una tabla protegida por `active_account_required_*`
- THEN la política restrictiva rechaza el acceso

### Requirement: Inicio de sesión de una cuenta desactivada
Si una cuenta desactivada inicia sesión o la app la detecta al arrancar o al volver a primer plano, el sistema MUST cerrar la sesión, MUST mostrar Login con "Esta cuenta está desactivada" y MUST NOT llevar a la pantalla de apelación.

#### Scenario: Login posterior
- GIVEN una cuenta desactivada
- WHEN inicia sesión con credenciales válidas
- THEN la sesión se cierra y Login muestra "Esta cuenta está desactivada"

#### Scenario: Volver a la app
- GIVEN una cuenta desactivada por un moderador mientras la app estaba en segundo plano
- WHEN el usuario vuelve a la app
- THEN la sesión se cierra y Login muestra "Esta cuenta está desactivada"

### Requirement: No regresión del estado de cuenta
Las cuentas activas y suspendidas MUST comportarse igual que antes del cambio.

#### Scenario: Cuenta suspendida
- GIVEN una cuenta con suspensión activa
- WHEN inicia sesión
- THEN va a la pantalla de apelación como antes

#### Scenario: Cuenta activa
- GIVEN una cuenta sin suspensión ni desactivación
- WHEN inicia sesión
- THEN llega al menú principal y `is_active_account()` devuelve `true`

### Requirement: Desactivación por moderador tras revisar un reporte
`ReportedUserDetailScreen` MUST ofrecer al moderador la acción "Desactivar cuenta", que muestra un diálogo de confirmación "¿Desactivar la cuenta de {apodo}?" con un campo "Motivo" obligatorio y **sin** contraseña. Al confirmar, `moderator_deactivate_account(p_report_id, p_reason)` MUST desactivar y anonimizar la cuenta, MUST dejar el reporte en `Resuelto` y MUST registrar la sanción `'Desactivación de cuenta'` en `moderation_sanctions`; la app MUST mostrar "Cuenta desactivada".

#### Scenario: Moderador desactiva una cuenta
- GIVEN un moderador revisando un reporte de usuario sobre "UserX"
- WHEN presiona "Desactivar cuenta", escribe el motivo "Acoso reiterado" y confirma
- THEN la cuenta de "UserX" queda desactivada y anonimizada, el reporte pasa a `Resuelto`, se registra la sanción y se muestra "Cuenta desactivada"

#### Scenario: Motivo vacío
- GIVEN el diálogo del moderador con el motivo vacío
- WHEN presiona "Desactivar"
- THEN muestra "El motivo es obligatorio" y no llama al backend

#### Scenario: Usuario sin rol de moderador (llamada directa)
- GIVEN un usuario sin rol `moderator`
- WHEN llama `moderator_deactivate_account`
- THEN se rechaza con "Solo moderación puede desactivar cuentas" y nada cambia

#### Scenario: Desactivación sin bloqueo por misiones
- GIVEN "UserX" participa en una misión `En progreso`
- WHEN el moderador confirma la desactivación
- THEN la cuenta se desactiva igualmente (el bloqueo por misiones aplica solo a la desactivación propia)

### Requirement: Errores de red y servidor
El sistema MUST informar fallos sin detalles técnicos y MUST dejar la cuenta y la sesión como estaban.

#### Scenario: Sin conexión
- GIVEN dispositivo sin red
- WHEN el usuario confirma la desactivación
- THEN muestra "Sin conexión. Intenta de nuevo" y la sesión sigue activa

#### Scenario: Error del servidor
- GIVEN el RPC falla con un error inesperado
- WHEN el usuario confirma la desactivación
- THEN muestra "No fue posible desactivar la cuenta. Intenta de nuevo." y no cierra la sesión
