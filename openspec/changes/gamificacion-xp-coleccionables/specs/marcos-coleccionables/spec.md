# Especificación marcos-coleccionables (HU-082, HU-083, HU-085, HU-086)

## Purpose
Entregar marcos pixel para la foto de perfil desbloqueados por nivel, listarlos en la Mochila de Coleccionables, permitir equiparlos y retirarlos, y mostrar el marco equipado en toda la aplicación.

## Supuestos
- Catálogo fijo: Madera (nivel 3), Bronce (5), Plata (10), Oro (15), Diamante (20). Un marco está desbloqueado si nivel ≥ requerido; el desbloqueo se deriva del nivel, no se guarda.
- `profiles.equipped_frame` guarda el código del marco o `NULL`. Solo cambia vía RPC `equip_frame` / `unequip_frame`.
- Las notificaciones usan `user_notifications` (bandeja y badge existentes).

## Requirements

### Requirement: Desbloqueo por nivel con notificación (HU-082)
Cuando el nivel de un usuario cruza el umbral de un marco, el sistema MUST dejar ese marco desbloqueado e insertar una notificación "¡Desbloqueaste el Marco de {nombre}!". Si cruza varios umbrales a la vez, MUST notificar cada marco una sola vez.

#### Scenario: Nivel 5 otorga Marco de Bronce
- GIVEN un solucionador en Nivel 4
- WHEN una verificación lo lleva a Nivel 5
- THEN el Marco de Bronce queda desbloqueado y recibe "¡Desbloqueaste el Marco de Bronce!" en la bandeja

#### Scenario: Varios marcos de golpe
- GIVEN un usuario en Nivel 2 que pasa a Nivel 5
- WHEN se procesa el ascenso
- THEN recibe dos notificaciones (Madera y Bronce)

#### Scenario: Sin umbral
- GIVEN un usuario que sube de Nivel 6 a Nivel 7
- WHEN se procesa el ascenso
- THEN no se crea ninguna notificación de marco

#### Scenario: Sin duplicados
- GIVEN una verificación ya procesada
- WHEN se reintenta
- THEN no se crean notificaciones adicionales

#### Scenario: Backfill silencioso
- GIVEN un usuario con XP retroactiva equivalente a Nivel 10
- WHEN corre la migración
- THEN Madera, Bronce y Plata quedan desbloqueados sin notificaciones

### Requirement: Mochila de Coleccionables (HU-083)
La pantalla Mochila MUST ser accesible desde Mi perfil y desde el atajo "Mochila" del menú principal, y MUST listar los cinco marcos diferenciando desbloqueados (con acción) de bloqueados (con "Se desbloquea en el nivel N").

#### Scenario: Acceso desde dos puntos
- GIVEN un usuario en el menú principal o en Mi perfil
- WHEN toca "Mochila"
- THEN se abre la Mochila de Coleccionables (no un marcador de posición)

#### Scenario: Desbloqueados y bloqueados
- GIVEN un usuario en Nivel 5
- WHEN examina la Mochila
- THEN Madera y Bronce aparecen desbloqueados con "Equipar", y Plata, Oro y Diamante bloqueados con "Se desbloquea en el nivel 10", "15" y "20"

#### Scenario: Usuario sin marcos
- GIVEN un usuario en Nivel 1
- WHEN abre la Mochila
- THEN los cinco marcos aparecen bloqueados y ninguno ofrece "Equipar"

### Requirement: Equipar marco desbloqueado (HU-085)
El usuario MUST poder equipar solo marcos desbloqueados mediante "Equipar". El servidor MUST validar que el nivel sea ≥ requerido. Equipar otro marco MUST reemplazar el anterior.

#### Scenario: Equipamiento exitoso
- GIVEN un usuario en Nivel 5 con Bronce desbloqueado
- WHEN presiona "Equipar" en Bronce
- THEN `equipped_frame` = Bronce y su foto pública lo muestra

#### Scenario: Reemplazo
- GIVEN Madera equipado y Bronce desbloqueado
- WHEN equipa Bronce
- THEN solo Bronce queda equipado

#### Scenario: Marco bloqueado rechazado
- GIVEN un usuario en Nivel 4
- WHEN invoca `equip_frame('bronce')` por RPC directo
- THEN el servidor rechaza la operación y `equipped_frame` no cambia

#### Scenario: Código inexistente
- GIVEN cualquier usuario
- WHEN invoca `equip_frame` con un código fuera del catálogo
- THEN el servidor lo rechaza

#### Scenario: Sin conexión al equipar
- GIVEN el dispositivo sin conexión
- WHEN presiona "Equipar"
- THEN la UI muestra un error de conexión y el estado equipado no cambia

### Requirement: Desequipar marco (HU-086)
Con un marco equipado, la Mochila MUST ofrecer "Desequipar"; al ejecutarlo `equipped_frame` MUST quedar `NULL` y la foto volver al formato estándar. Sin marco equipado MUST NOT mostrarse "Desequipar".

#### Scenario: Retiro exitoso
- GIVEN Bronce equipado
- WHEN presiona "Desequipar"
- THEN `equipped_frame` es nulo y la foto se muestra sin marco

#### Scenario: Sin marco activo
- GIVEN ningún marco equipado
- WHEN abre la Mochila
- THEN no hay opción "Desequipar"

#### Scenario: Desequipar es idempotente
- GIVEN `equipped_frame` nulo
- WHEN se invoca `unequip_frame`
- THEN termina sin error y sigue nulo

### Requirement: Marco visible en la aplicación (HU-085, HU-086)
El marco equipado MUST dibujarse alrededor de la foto en el menú principal, Mi perfil, `PublicProfileSheet`, `PublicProfileScreen` y las tarjetas de postulantes (`ApplicantCards`), y SHOULD NOT mostrarse en `InitialProfileScreen`, Editar perfil ni el panel en vivo con iniciales.

#### Scenario: Visible a otros usuarios
- GIVEN un solucionador con Oro equipado
- WHEN un publicador ve su tarjeta de postulante o su perfil público
- THEN la foto aparece con marco Oro

#### Scenario: Sin marco
- GIVEN un usuario sin marco equipado
- WHEN se muestra su foto en cualquiera de los cinco puntos
- THEN se ve en formato estándar

### Requirement: Marco protegido contra escritura del cliente
El cliente MUST NOT poder escribir `equipped_frame` directamente; solo MAY hacerlo mediante `equip_frame` / `unequip_frame`, ejecutables solo por usuarios autenticados.

#### Scenario: UPDATE directo rechazado
- GIVEN un usuario autenticado
- WHEN ejecuta `UPDATE profiles SET equipped_frame = 'diamante'`
- THEN la operación es rechazada

#### Scenario: RPC anónimo
- GIVEN una sesión anónima
- WHEN invoca `equip_frame`
- THEN el servidor deniega la ejecución
