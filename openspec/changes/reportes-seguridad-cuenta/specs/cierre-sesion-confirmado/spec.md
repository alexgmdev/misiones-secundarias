# Especificación cierre-sesion-confirmado (HU-123 + Ajustes)

## Purpose
Cerrar la sesión con una ventana de confirmación, tanto desde las pantallas de moderación (HU-123) como desde Ajustes, para evitar salidas accidentales y proteger el panel administrativo.

## Supuestos
- No existe perfil de moderador (HU-115 fuera de alcance): la opción vive en la `TopAppBar` de `AdminPanelScreen` y `ModerationReportsScreen` (D18).
- Un único `SignOutConfirmDialog` compartido (sin estado, textos parametrizables); el cierre usa `SignOutUseCase` existente.
- Destinos: moderación → **Login**; Ajustes → **Welcome** con el aviso actual "Sesión cerrada correctamente".
- Sin cambios de base de datos.

## Requirements

### Requirement: Acceso desde las pantallas de moderación
`AdminPanelScreen` y `ModerationReportsScreen` MUST mostrar en su barra superior un ícono con descripción de contenido "Cerrar sesión".

#### Scenario: Ícono visible para el moderador
- GIVEN un moderador con sesión activa en el panel de administración o en la cola de reportes
- WHEN se muestra la pantalla
- THEN la barra superior contiene el ícono "Cerrar sesión"

### Requirement: Ventana de confirmación de moderación
Al presionar "Cerrar sesión" en una pantalla de moderación el sistema MUST mostrar un diálogo con título "¿Cerrar sesión de moderación?", mensaje "Se cerrará el acceso al panel de moderación en este dispositivo." y botones "Cerrar sesión" y "Cancelar", y MUST NOT cerrar la sesión hasta que el moderador confirme.

#### Scenario: Mostrar confirmación
- GIVEN un moderador en `ModerationReportsScreen`
- WHEN presiona el ícono "Cerrar sesión"
- THEN se muestra el diálogo "¿Cerrar sesión de moderación?" y la sesión sigue activa

#### Scenario: Cancelar
- GIVEN el diálogo de confirmación abierto
- WHEN el moderador presiona "Cancelar" o toca fuera del diálogo
- THEN el diálogo se cierra, no se invoca `SignOutUseCase` y permanece en la misma pantalla

#### Scenario: Doble toque mientras cierra
- GIVEN el moderador confirmó y el cierre está en curso
- WHEN vuelve a presionar "Cerrar sesión" o "Cancelar"
- THEN los botones están deshabilitados, se muestra un indicador de carga y `SignOutUseCase` se invoca una sola vez

### Requirement: Cierre confirmado del moderador
Al confirmar desde una pantalla de moderación el sistema MUST invalidar la sesión activa y MUST navegar a la pantalla de inicio de sesión (Login), sin permitir volver atrás al panel.

#### Scenario: Cierre de sesión confirmado
- GIVEN que el moderador presiona "Cerrar Sesión"
- WHEN confirma la salida en la ventana emergente
- THEN el sistema liquida la sesión y retorna a la vista de login

#### Scenario: Atrás tras cerrar sesión
- GIVEN el moderador acaba de cerrar sesión y está en Login
- WHEN presiona Atrás
- THEN no regresa al panel de moderación

### Requirement: Confirmación en Ajustes
El botón "Cerrar sesión" de Ajustes MUST mostrar el diálogo con título "¿Cerrar sesión?" y mensaje "Tendrás que volver a iniciar sesión para usar la app."; al confirmar MUST cerrar la sesión y navegar a Welcome mostrando "Sesión cerrada correctamente".

#### Scenario: Confirmar desde Ajustes
- GIVEN un usuario con sesión activa en Ajustes
- WHEN presiona "Cerrar sesión" y confirma
- THEN la sesión se cierra y se muestra Welcome con el aviso "Sesión cerrada correctamente"

#### Scenario: Cancelar desde Ajustes
- GIVEN un usuario en Ajustes con el diálogo "¿Cerrar sesión?" abierto
- WHEN presiona "Cancelar"
- THEN sigue en Ajustes con la sesión activa y no se invoca `SignOutUseCase`

### Requirement: Fallo al cerrar sesión
Si el cierre de sesión falla, el sistema MUST mantener al usuario en la pantalla actual y MUST mostrar un mensaje sin detalles técnicos.

#### Scenario: Error al cerrar sesión de moderación
- GIVEN un moderador cuyo cierre de sesión falla en el backend
- WHEN confirma "Cerrar sesión"
- THEN el diálogo se cierra, permanece en la pantalla de moderación y se muestra "No fue posible cerrar sesión. Intenta de nuevo."
