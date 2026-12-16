# Especificación alerta-panico (HU-073)

## Purpose
Ofrecer a los participantes de una misión en ejecución un botón de pánico que envíe una alerta prioritaria e inmediata a moderación con los datos del usuario, de la misión y, si está disponible, la ubicación.

## Supuestos
- Participante = solucionador con postulación `Aceptado` o publicador de la misión; misión en estado `En progreso` (D15, D17).
- Tabla `mission_panic_alerts(id, mission_id, user_id, lat, lon, accuracy_m, status 'Abierta'|'Atendida', created_at)`; RPC `send_panic_alert(p_mission_id, p_lat, p_lon, p_accuracy_m)` `SECURITY DEFINER`.
- Los moderadores (rol `moderator`) reciben una fila en `user_notifications`; sin push, sin "Llamar al 123" (fuera de alcance).
- Ubicación vía `LocationProvider` (Fused) con timeout de 5 s; sin permiso o sin señal la alerta se envía igual sin coordenadas (D16).
- `ParticipantAlert` (HU-061) es otra cosa y no se modifica.

## Requirements

### Requirement: Botón de pánico visible durante la ejecución
El botón "Pánico" MUST mostrarse como botón flotante destacado en `SolverLiveActions` (solucionador `Aceptado`) y en `LiveMissionPanelScreen` (publicador) mientras la misión esté `En progreso`, y MUST NOT mostrarse en otros estados.

#### Scenario: Solucionador en ejecución
- GIVEN un solucionador `Aceptado` en una misión `En progreso`
- WHEN abre su vista en vivo
- THEN ve el botón "Pánico" en una esquina de la interfaz

#### Scenario: Publicador en ejecución
- GIVEN el publicador con `LiveMissionPanelScreen` de una misión `En progreso`
- WHEN se muestra el panel
- THEN ve el botón "Pánico"

#### Scenario: Misión no iniciada
- GIVEN una misión `Asignada`
- WHEN el solucionador o el publicador abren sus vistas
- THEN no se muestra el botón "Pánico"

### Requirement: Confirmación de un toque
Al presionar "Pánico" el sistema MUST mostrar un diálogo "¿Enviar alerta de emergencia?" con el mensaje "Moderación recibirá tu ubicación y los datos de la misión." y los botones "Enviar alerta" y "Cancelar"; un solo toque en "Enviar alerta" MUST enviarla.

#### Scenario: Cancelar
- GIVEN el diálogo de pánico abierto
- WHEN presiona "Cancelar"
- THEN no se envía ninguna alerta ni se solicita la ubicación

### Requirement: Envío de la alerta con datos del usuario y la misión
Al confirmar, el sistema MUST registrar una alerta `Abierta` con el usuario, la misión y la ubicación disponible, y MUST mostrar "Alerta enviada. Moderación fue notificada.".

#### Scenario: Activación de botón de emergencia
- GIVEN que un participante detecta un riesgo físico
- WHEN presiona el botón "Pánico" y confirma "Enviar alerta"
- THEN el sistema emite una notificación de emergencia con datos del usuario y misión, y muestra "Alerta enviada. Moderación fue notificada."

#### Scenario: Con ubicación
- GIVEN permiso de ubicación concedido y señal disponible
- WHEN se envía la alerta
- THEN la alerta guarda `lat`, `lon` y `accuracy_m`

### Requirement: Ubicación opcional y acotada
El sistema MUST esperar la ubicación como máximo 5 segundos; sin permiso, sin señal o al agotar el tiempo MUST enviar la alerta sin coordenadas y MUST NOT bloquear el envío pidiendo permisos.

#### Scenario: Sin permiso de ubicación
- GIVEN el usuario negó el permiso de ubicación
- WHEN confirma "Enviar alerta"
- THEN la alerta se registra con `lat`, `lon` y `accuracy_m` nulos y se muestra "Alerta enviada. Moderación fue notificada."

#### Scenario: Timeout de ubicación
- GIVEN el proveedor de ubicación no responde en 5 segundos
- WHEN confirma "Enviar alerta"
- THEN la alerta se envía sin coordenadas al cumplirse el tiempo

### Requirement: Notificación a moderación
El RPC MUST insertar una notificación para cada usuario con rol `moderator` con el título "Alerta de emergencia" y el mensaje "{apodo} activó el botón de pánico en «{título}»".

#### Scenario: Moderadores notificados
- GIVEN dos moderadores registrados
- WHEN "Rayo" envía una alerta en la misión "Mudanza en San Antonio"
- THEN ambos reciben en la campana "Rayo activó el botón de pánico en «Mudanza en San Antonio»"

### Requirement: Alertas en el panel de moderación
`ModerationReportsScreen` MUST mostrar una sección destacada "Alertas de emergencia" con las alertas `Abiertas` (más reciente primero), indicando usuario, misión, hora y coordenadas o "Ubicación no disponible". La sección MUST ocultarse si no hay alertas abiertas.

#### Scenario: Ver alerta abierta
- GIVEN una alerta `Abierta` con coordenadas
- WHEN un moderador abre la cola de reportes
- THEN ve la alerta en "Alertas de emergencia" con usuario, misión, hora y coordenadas

#### Scenario: Alerta sin ubicación
- GIVEN una alerta `Abierta` sin coordenadas
- WHEN se muestra en la sección
- THEN indica "Ubicación no disponible"

#### Scenario: Solo moderadores leen alertas
- GIVEN un usuario sin rol `moderator`
- WHEN consulta `mission_panic_alerts`
- THEN no obtiene alertas de otros usuarios

### Requirement: Reglas de negocio en el servidor
El RPC MUST rechazar el envío si el usuario no participa en la misión (`Aceptado` o publicador) o si la misión no está `En progreso`, y MUST rechazar cuentas suspendidas o desactivadas (`is_active_account()`).

#### Scenario: No participante (llamada directa)
- GIVEN un usuario sin postulación `Aceptado` que no es el publicador
- WHEN llama `send_panic_alert` para esa misión
- THEN se rechaza con "Solo los participantes de la misión pueden enviar alertas"

#### Scenario: Misión no en progreso
- GIVEN una misión que acaba de pasar a `Completada`
- WHEN el participante confirma "Enviar alerta"
- THEN muestra "La misión no está en progreso" y no se registra alerta

### Requirement: Errores de red con reintento visible
Ante un fallo de red o servidor el sistema MUST mostrar "No se pudo enviar la alerta" con el botón "Reintentar", que reenvía la misma alerta sin volver a confirmar.

#### Scenario: Error de red
- GIVEN dispositivo sin red
- WHEN confirma "Enviar alerta"
- THEN muestra "No se pudo enviar la alerta" con "Reintentar"

#### Scenario: Reintento exitoso
- GIVEN el mensaje de error con "Reintentar" visible
- WHEN recupera la red y presiona "Reintentar"
- THEN la alerta se registra y se muestra "Alerta enviada. Moderación fue notificada."
