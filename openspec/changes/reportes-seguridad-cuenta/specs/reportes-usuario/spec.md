# Especificación reportes-usuario (HU-098, HU-099)

## Purpose
Permitir que un usuario registrado reporte una misión sospechosa o peligrosa (HU-098) o a otro usuario por conducta inadecuada (HU-099), para que el reporte ingrese a la cola de moderación existente.

## Supuestos
- Los reportes se insertan en `moderation_reports` mediante el RPC `submit_moderation_report` (D4); los moderadores los ven en `ModerationReportsScreen` sin cambios.
- `target_type` es `'Misión'` o `'Usuario'` y `target_id` es el **UUID** de la misión o del usuario.
- Catálogo fijo de motivos (D2), guardado como texto en `reason`:
  - Misión: "Información falsa", "Estafa o fraude", "Actividad peligrosa", "Contenido inapropiado", "Otro".
  - Usuario: "Conducta irrespetuosa", "Acoso", "Suplantación", "Comportamiento peligroso", "Otro".
- Prioridad asignada por el servidor: `Alta` para "Actividad peligrosa", "Comportamiento peligroso" y "Acoso"; `Media` para el resto.
- Una sola hoja compartida `ReportSheet` (D5).

## Requirements

### Requirement: Punto de entrada "Reportar misión"
`MissionDetailScreen` MUST ofrecer la opción "Reportar misión" en el menú ⋮ de la barra superior y MUST ocultarla cuando el usuario actual es el publicador de la misión.

#### Scenario: Opción visible para terceros
- GIVEN un usuario que visualiza una misión publicada por otra persona
- WHEN abre el menú ⋮ de la ficha
- THEN ve la opción "Reportar misión"

#### Scenario: Opción oculta para el publicador
- GIVEN el publicador visualizando su propia misión
- WHEN abre el menú ⋮ (o el menú no se muestra)
- THEN no existe la opción "Reportar misión"

### Requirement: Punto de entrada "Reportar usuario"
`PublicProfileSheet` MUST ofrecer la opción "Reportar usuario" y MUST ocultarla cuando el perfil consultado es el del usuario actual.

#### Scenario: Opción visible en el perfil de otro miembro
- GIVEN un usuario consultando el perfil público de "UserX"
- WHEN se despliega la tarjeta de perfil
- THEN ve la opción "Reportar usuario"

#### Scenario: Opción oculta en el perfil propio
- GIVEN un usuario consultando su propio perfil público
- WHEN se despliega la tarjeta
- THEN no existe la opción "Reportar usuario"

### Requirement: Formulario de reporte
`ReportSheet` MUST mostrar el título "Reportar misión" o "Reportar usuario" según el destino, la lista de motivos del catálogo correspondiente (selección única), un campo "Describe lo que pasó" y el botón "Enviar reporte".

#### Scenario: Motivos de misión
- GIVEN el usuario presionó "Reportar misión"
- WHEN se abre la hoja
- THEN ve los motivos "Información falsa", "Estafa o fraude", "Actividad peligrosa", "Contenido inapropiado" y "Otro"

#### Scenario: Motivos de usuario
- GIVEN el usuario presionó "Reportar usuario"
- WHEN se abre la hoja
- THEN ve los motivos "Conducta irrespetuosa", "Acoso", "Suplantación", "Comportamiento peligroso" y "Otro"

### Requirement: No se permiten reportes vacíos
El motivo MUST ser obligatorio. La descripción MUST tener entre 10 y 500 caracteres (sin contar espacios de los extremos) cuando el motivo es "Otro", y MUST NOT superar 500 caracteres en cualquier caso. La validación MUST hacerse en la app (`ReportValidator`) antes de llamar al backend y MUST repetirse en el RPC.

#### Scenario: Sin motivo
- GIVEN la hoja de reporte sin motivo seleccionado
- WHEN presiona "Enviar reporte"
- THEN muestra "Selecciona un motivo" y no llama al backend

#### Scenario: "Otro" sin descripción suficiente
- GIVEN motivo "Otro" y descripción "feo"
- WHEN presiona "Enviar reporte"
- THEN muestra "Describe el motivo (mínimo 10 caracteres)" y no llama al backend

#### Scenario: Descripción demasiado larga
- GIVEN cualquier motivo y una descripción de 501 caracteres
- WHEN presiona "Enviar reporte"
- THEN muestra "La descripción no puede superar 500 caracteres" y no llama al backend

#### Scenario: Motivo distinto de "Otro" sin descripción
- GIVEN motivo "Acoso" y descripción vacía
- WHEN presiona "Enviar reporte"
- THEN el reporte se envía (la descripción es opcional)

### Requirement: Envío exitoso a la cola de moderación
Con datos válidos el sistema MUST registrar el reporte con estado `Pendiente`, el `reporter_id` de la sesión y la prioridad del servidor, MUST cerrar la hoja y MUST mostrar "Reporte enviado. Moderación lo revisará pronto.".

#### Scenario: Envío exitoso de reporte de misión
- GIVEN que el usuario identifica una misión engañosa
- WHEN presiona "Reportar misión", elige motivo "Información falsa" y envía
- THEN el sistema registra el reporte `Pendiente` de tipo `Misión` con el UUID de la misión, muestra "Reporte enviado. Moderación lo revisará pronto." y el reporte aparece en la cola de moderación

#### Scenario: Reporte de usuario ofensivo
- GIVEN que el usuario recibe tratos irrespetuosos de "UserX"
- WHEN ingresa a su perfil, presiona "Reportar usuario", elige "Conducta irrespetuosa" y envía
- THEN ingresa un reporte formal de tipo `Usuario` con el UUID de "UserX" a la cola de moderación

#### Scenario: Prioridad alta por peligro
- GIVEN un usuario que reporta una misión con motivo "Actividad peligrosa"
- WHEN el reporte se registra
- THEN su prioridad es `Alta`

### Requirement: Reglas de negocio en el servidor
El RPC MUST rechazar: destino inexistente, reportarse a sí mismo, reportar la misión propia y un reporte duplicado del mismo usuario sobre el mismo destino mientras el anterior esté `Pendiente` o `En revisión`. Cada rechazo MUST mostrarse con un mensaje legible y MUST conservar lo escrito en la hoja.

#### Scenario: Reporte duplicado abierto
- GIVEN un usuario con un reporte `Pendiente` sobre la misión M
- WHEN envía otro reporte sobre M
- THEN muestra "Ya tienes un reporte abierto sobre esto" y no se crea un segundo reporte

#### Scenario: Nuevo reporte tras resolución
- GIVEN un usuario cuyo reporte anterior sobre M está `Resuelto`
- WHEN envía un nuevo reporte sobre M
- THEN el reporte se registra

#### Scenario: Reportarse a sí mismo (llamada directa)
- GIVEN una llamada al RPC con `target_type = 'Usuario'` y `target_id` igual al usuario de la sesión
- WHEN se ejecuta
- THEN se rechaza con "No puedes reportarte a ti mismo"

#### Scenario: Reportar la misión propia (llamada directa)
- GIVEN una llamada al RPC sobre una misión cuyo `publisher_id` es el usuario de la sesión
- WHEN se ejecuta
- THEN se rechaza con "No puedes reportar tu propia misión"

#### Scenario: Destino inexistente
- GIVEN una misión que fue eliminada mientras la hoja estaba abierta
- WHEN envía el reporte
- THEN muestra "Lo que intentas reportar ya no está disponible"

### Requirement: Errores de red y servidor
El sistema MUST informar fallos sin exponer detalles técnicos, MUST conservar el motivo y la descripción y MUST evitar el doble envío mientras la solicitud está en curso.

#### Scenario: Sin conexión
- GIVEN dispositivo sin red
- WHEN presiona "Enviar reporte" con datos válidos
- THEN muestra "Sin conexión. Intenta de nuevo" y conserva lo escrito

#### Scenario: Error del servidor
- GIVEN el backend falla con un error inesperado
- WHEN presiona "Enviar reporte"
- THEN muestra "No fue posible enviar el reporte. Intenta de nuevo."
