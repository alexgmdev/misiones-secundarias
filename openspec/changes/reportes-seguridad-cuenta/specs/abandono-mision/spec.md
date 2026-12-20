# Especificación abandono-mision (HU-074)

## Purpose
Permitir que un solucionador aceptado se retire individualmente de una misión en ejecución, desapareciendo de los paneles en vivo y notificando la baja al publicador.

## Supuestos
- Abandonar ≠ rendición (HU-063): la rendición es un voto grupal que cancela la misión; el abandono retira a **un** participante y la misión sigue.
- Estado nuevo `Abandonado` en `applications.status` (CHECK reconstruido con todos los valores actuales de la BD real, incluido `'Cancelada por moderación'`) y tabla `mission_abandonments` con la hora (D8). Sin columnas ni grants nuevos en `applications`.
- Toda la operación pasa por el RPC `abandon_mission(p_application_id)` `SECURITY DEFINER`.
- La notificación al publicador va por `user_notifications` (campana existente); sin push.
- El panel del publicador ya filtra participantes `Aceptado` (`GetLivePanelParticipantsUseCase`), y las políticas de ánimo, señales y voto exigen `Aceptado` (D9).

## Requirements

### Requirement: Botón "Abandonar misión"
`SolverLiveActions` MUST mostrar el botón "Abandonar misión" (color `AlertCoral`) solo cuando la postulación del usuario está `Aceptado` y la misión está `En progreso`.

#### Scenario: Botón visible en ejecución
- GIVEN un solucionador `Aceptado` en una misión `En progreso`
- WHEN abre su vista en vivo
- THEN ve el botón "Abandonar misión"

#### Scenario: Botón oculto fuera de ejecución
- GIVEN un solucionador `Aceptado` en una misión `Asignada` (aún no iniciada)
- WHEN abre "Mis postulaciones"
- THEN no ve el botón "Abandonar misión"

### Requirement: Advertencia antes de abandonar
Al presionar el botón el sistema MUST mostrar un diálogo con título "¿Abandonar la misión?", mensaje "Dejarás de participar en «{título}». El publicador será notificado y no podrás volver a unirte." y botones "Abandonar" y "Cancelar".

#### Scenario: Mostrar advertencia
- GIVEN un solucionador en la vista en vivo
- WHEN presiona "Abandonar misión"
- THEN se muestra el diálogo "¿Abandonar la misión?"

#### Scenario: Cancelar el abandono
- GIVEN el diálogo de advertencia abierto
- WHEN presiona "Cancelar"
- THEN el diálogo se cierra, no se invoca `AbandonMissionUseCase` y sigue participando

### Requirement: Retiro confirmado
Al confirmar, el sistema MUST cambiar la postulación a `Abandonado`, MUST registrar la hora en `mission_abandonments` y MUST devolver al solucionador al menú principal con el aviso "Abandonaste la misión".

#### Scenario: Retiro voluntario de misión en curso
- GIVEN que el solucionador debe retirarse por emergencia personal
- WHEN presiona "Abandonar misión" y confirma
- THEN su avatar es eliminado del panel del publicador y vuelve al menú principal

#### Scenario: Registro de la hora
- GIVEN un abandono confirmado a las 15:42
- WHEN se consulta `mission_abandonments`
- THEN existe una fila con esa `application_id`, la misión, el solucionador y `abandoned_at` 15:42

#### Scenario: Doble toque
- GIVEN el abandono está en curso
- WHEN el usuario vuelve a presionar "Abandonar"
- THEN el botón está deshabilitado y el caso de uso se invoca una sola vez

### Requirement: Notificación de la baja
El RPC MUST insertar una notificación para el publicador con el título "Un participante abandonó la misión" y el mensaje "{apodo} abandonó la misión «{título}»".

#### Scenario: Publicador notificado
- GIVEN el solucionador "Rayo" abandona la misión "Mudanza en San Antonio"
- WHEN el publicador abre la campana de notificaciones
- THEN ve "Rayo abandonó la misión «Mudanza en San Antonio»"

### Requirement: Efectos en la ejecución en vivo
Tras abandonar, el solucionador MUST desaparecer de todos los paneles en vivo y MUST perder de inmediato los permisos de ánimo, señales de progreso y voto de rendición, porque ya no está `Aceptado`.

#### Scenario: Panel del publicador
- GIVEN el publicador con `LiveMissionPanelScreen` abierto
- WHEN el panel se actualiza tras el abandono
- THEN el avatar del solucionador ya no aparece

#### Scenario: Sin permisos tras abandonar
- GIVEN un solucionador con postulación `Abandonado`
- WHEN intenta enviar una señal de progreso o votar la rendición
- THEN el backend lo rechaza por no estar `Aceptado`

### Requirement: Reglas de negocio en el servidor
El RPC MUST rechazar la operación si la postulación no es del usuario actual, si no está `Aceptado` o si la misión no está `En progreso`, mostrando un mensaje legible y sin cambiar ningún estado.

#### Scenario: Misión fuera de ejecución
- GIVEN una postulación `Aceptado` en una misión que acaba de pasar a `Completada`
- WHEN el solucionador confirma el abandono
- THEN muestra "Solo puedes abandonar una misión en progreso" y la postulación no cambia

#### Scenario: Postulación ajena (llamada directa)
- GIVEN una llamada al RPC con la postulación de otro usuario
- WHEN se ejecuta
- THEN se rechaza con "Esta postulación no te pertenece" y nada cambia

#### Scenario: Ya abandonada
- GIVEN una postulación con estado `Abandonado`
- WHEN se vuelve a llamar al RPC
- THEN se rechaza con "Solo puedes abandonar una misión en progreso"

### Requirement: Errores de red y servidor
El sistema MUST informar fallos sin detalles técnicos y MUST dejar al usuario en la vista en vivo para reintentar.

#### Scenario: Sin conexión
- GIVEN dispositivo sin red
- WHEN confirma el abandono
- THEN muestra "Sin conexión. Intenta de nuevo" y sigue en la vista en vivo

#### Scenario: Error del servidor
- GIVEN el backend falla con un error inesperado
- WHEN confirma el abandono
- THEN muestra "No fue posible abandonar la misión. Intenta de nuevo."
