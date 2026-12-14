# Especificación seguimiento-reportes (HU-103)

## Purpose
Permitir que el usuario consulte en "Mis reportes" el estado de seguimiento de las denuncias que envió, sin revelar sanciones privadas ni datos internos de moderación.

## Supuestos
- Fuente única: RPC `get_my_reports()` `SECURITY DEFINER` (D6), que devuelve solo `id`, `target_type`, `target_label`, `reason`, `public_status` y `created_at` de los reportes donde `reporter_id = auth.uid()`.
- `target_label`: título de la misión o apodo del usuario denunciado; "Misión no disponible" / "Usuario no disponible" si el destino ya no existe o está anonimizado.
- Mapeo de estados (D7): `Pendiente` → "Recibido"; `En revisión` → "En revisión por moderación"; `Resuelto` y `Desestimado` → "Resuelto".
- El aviso en la campana al pasar a "En revisión" ya existe (`mark_moderation_report_in_review`); este change no agrega avisos nuevos.
- Entrada desde una tarjeta "Mis reportes" en Ajustes → Seguridad.

## Requirements

### Requirement: Acceso a "Mis reportes"
Ajustes MUST mostrar en la sección "Seguridad" la opción "Mis reportes", que abre la pantalla del mismo nombre; Atrás MUST volver a Ajustes.

#### Scenario: Abrir la vista
- GIVEN un usuario con sesión activa en Ajustes
- WHEN presiona "Mis reportes"
- THEN se muestra la pantalla "Mis reportes" con su lista

### Requirement: Lista de reportes propios
La pantalla MUST listar solo los reportes enviados por el usuario actual, ordenados del más reciente al más antiguo, mostrando por cada uno el tipo ("Misión" o "Usuario"), el destino (`target_label`), el motivo, la fecha de envío y la etiqueta de estado público.

#### Scenario: Consultar reporte en revisión
- GIVEN que el usuario reportó una misión ayer y moderación lo marcó "En revisión"
- WHEN ingresa a "Mis reportes"
- THEN observa la denuncia con la etiqueta "En revisión por moderación"

#### Scenario: Orden por fecha
- GIVEN un usuario con reportes enviados el 1 y el 3 de diciembre
- WHEN abre "Mis reportes"
- THEN el reporte del 3 de diciembre aparece primero

#### Scenario: Solo reportes propios
- GIVEN los usuarios A y B tienen reportes enviados
- WHEN A abre "Mis reportes"
- THEN solo ve los reportes cuyo denunciante es A

### Requirement: Estados visibles
El sistema MUST traducir el estado interno al estado público según el mapeo y MUST NOT mostrar los valores internos `Pendiente` ni `Desestimado`.

#### Scenario: Reporte pendiente
- GIVEN un reporte con estado interno `Pendiente`
- WHEN se muestra en la lista
- THEN su etiqueta es "Recibido"

#### Scenario: Reporte desestimado
- GIVEN un reporte con estado interno `Desestimado`
- WHEN se muestra en la lista
- THEN su etiqueta es "Resuelto"

#### Scenario: Reporte resuelto
- GIVEN un reporte con estado interno `Resuelto`
- WHEN se muestra en la lista
- THEN su etiqueta es "Resuelto"

### Requirement: Privacidad de la moderación
La consulta MUST NOT devolver ni mostrar la prioridad, las sanciones aplicadas, el moderador que actuó ni datos privados del denunciado (nombre completo, teléfono, correo).

#### Scenario: Usuario sancionado
- GIVEN un reporte sobre "UserX" que terminó con su suspensión
- WHEN el denunciante abre "Mis reportes"
- THEN ve solo "Resuelto", sin mención de la suspensión ni de su duración

#### Scenario: Contrato del RPC
- GIVEN la función `get_my_reports()`
- WHEN se inspecciona su tipo de retorno
- THEN contiene exclusivamente `id`, `target_type`, `target_label`, `reason`, `public_status` y `created_at`

### Requirement: Estado vacío
Si el usuario no ha enviado reportes, la pantalla MUST mostrar "Aún no has enviado reportes" en lugar de la lista.

#### Scenario: Sin reportes
- GIVEN un usuario que nunca reportó nada
- WHEN abre "Mis reportes"
- THEN ve "Aún no has enviado reportes"

### Requirement: Actualización y errores
La lista MUST recargarse al entrar a la pantalla y al deslizar hacia abajo. Ante un fallo MUST mostrar un mensaje sin detalles técnicos y la opción "Reintentar".

#### Scenario: Sin conexión
- GIVEN dispositivo sin red
- WHEN abre "Mis reportes"
- THEN muestra "Sin conexión. Intenta de nuevo" y el botón "Reintentar"

#### Scenario: Reintento exitoso
- GIVEN la pantalla en estado de error
- WHEN recupera la red y presiona "Reintentar"
- THEN se muestra la lista de reportes

#### Scenario: Cambio de estado reflejado
- GIVEN un reporte "Recibido" que moderación acaba de pasar a "En revisión"
- WHEN el usuario desliza hacia abajo para actualizar
- THEN la etiqueta cambia a "En revisión por moderación"
