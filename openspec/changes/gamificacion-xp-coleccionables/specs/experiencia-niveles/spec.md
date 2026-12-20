# Especificación experiencia-niveles (HU-081, HU-084)

## Purpose
Otorgar XP al solucionador cuando su participación en una misión es verificada, derivar su nivel de la XP acumulada y mostrar el progreso real (perfil, menú y perfil público) con una animación única de la XP nueva.

## Supuestos
- Tipo de misión: `campo` o `remota`. Duración real = `mission_lifecycle_times.completed_at - started_at` (HU-072), en minutos completos.
- "Verificada" = existe fila en `mission_participation_verifications` (HU-067). Solo gana XP el solucionador de esa postulación.
- Curva: pasar del nivel N al N+1 cuesta `100·(N+1)` XP; nivel 1 con 0 XP. Umbrales acumulados: N2=200, N3=500, N4=900, N5=1400, N10=5400, N15=11900, N20=20900.
- El nivel se deriva de `profiles.xp_total`; `profiles.level` (legacy) ya no se lee. El cálculo vive en el servidor; el cliente solo lee.

## Requirements

### Requirement: Fórmula de XP por misión (HU-081)
Al verificarse una participación el sistema MUST otorgar XP = base + bonus, con base 100 (campo) o 60 (remota) y bonus de 1 XP por minuto real, con tope de +60. Si no existe duración (tiempos nulos o ausentes) el sistema MUST otorgar solo la base. El total MUST estar entre 60 y 160.

#### Scenario: Misión de campo con duración intermedia
- GIVEN una misión de campo con duración real de 30 minutos
- WHEN se verifica la participación
- THEN el solucionador recibe 130 XP

#### Scenario: Bonus con tope
- GIVEN una misión de campo con 90 minutos reales
- WHEN se verifica la participación
- THEN recibe 160 XP (100 + 60, no 190)

#### Scenario: Misión remota
- GIVEN una misión remota con 45 minutos reales
- WHEN se verifica la participación
- THEN recibe 105 XP

#### Scenario: Sin duración
- GIVEN una misión remota sin `started_at` o `completed_at`
- WHEN se verifica la participación
- THEN recibe solo 60 XP y la verificación no falla

#### Scenario: Duración menor a un minuto
- GIVEN una misión de campo con 59 segundos reales
- WHEN se verifica la participación
- THEN recibe 100 XP (bonus 0)

### Requirement: Otorgamiento automático y solo al solucionador (HU-081)
El otorgamiento MUST ejecutarse en el servidor al registrarse la verificación, sin acción del cliente, y MUST NOT dar XP al publicador ni a postulantes sin verificación.

#### Scenario: XP automática
- GIVEN un solucionador con 0 XP y una participación recién verificada de 100 XP
- WHEN se registra la verificación
- THEN su `xp_total` pasa a 100 y queda un evento con XP antes = 0 y después = 100

#### Scenario: Publicador sin XP
- GIVEN una misión cuya participación fue verificada
- WHEN se otorga la XP
- THEN el `xp_total` del publicador no cambia

### Requirement: Idempotencia por postulación (HU-081)
El sistema MUST otorgar XP como máximo una vez por postulación; reintentos o verificaciones repetidas MUST NOT duplicar XP ni notificaciones.

#### Scenario: Doble verificación
- GIVEN una postulación ya premiada con 130 XP
- WHEN se intenta verificar de nuevo la misma participación
- THEN `xp_total` no cambia y existe un solo evento de XP para esa postulación

### Requirement: Curva de niveles derivada (HU-084)
El nivel MUST derivarse de `xp_total` según la curva `100·(N+1)`. El cálculo MUST ser una función pura y su resultado MUST coincidir en cliente y servidor.

#### Scenario: Bordes de nivel
- GIVEN los valores de `xp_total` 0, 199, 200, 499 y 500
- WHEN se calcula el nivel
- THEN resultan Nivel 1 (0/200), Nivel 1 (199/200), Nivel 2 (0/300), Nivel 2 (299/300) y Nivel 3 (0/400)

#### Scenario: Subida de varios niveles de golpe
- GIVEN un solucionador con 0 XP
- WHEN su `xp_total` pasa a 1400 (p. ej. por backfill)
- THEN su nivel es 5 con 0 / 600 XP, habiendo cruzado los niveles 2, 3 y 4

#### Scenario: Una verificación cruza un solo nivel
- GIVEN un solucionador con 190 XP (Nivel 1)
- WHEN gana 160 XP
- THEN queda en 350 XP: Nivel 2 con 150 / 300 XP

### Requirement: Progreso visible en Mi perfil (HU-084)
Mi perfil MUST mostrar el nivel y la barra de progreso con el formato "Nivel N - X / Y XP", donde X es la XP dentro del nivel e Y el costo del siguiente.

#### Scenario: Nivel 4 con 350 / 500
- GIVEN un usuario con `xp_total` 1250
- WHEN abre Mi perfil
- THEN lee "Nivel 4 - 350 / 500 XP" y la barra al 70 %

#### Scenario: Usuario nuevo
- GIVEN un usuario con 0 XP
- WHEN abre Mi perfil
- THEN lee "Nivel 1 - 0 / 200 XP"

### Requirement: Progreso visible en menú y perfil público (HU-084)
La tarjeta del menú principal y `PublicProfileSheet` MUST mostrar el nivel real y MUST NOT usar valores fijos ni `profiles.level`.

#### Scenario: Menú principal
- GIVEN un usuario con `xp_total` 340
- WHEN carga el menú principal
- THEN la tarjeta muestra "Nivel 2" con 140 / 300 XP

#### Scenario: Perfil público de otro
- GIVEN un usuario con `xp_total` 500
- WHEN otro usuario abre su perfil público
- THEN ve "Nivel 3"

#### Scenario: Servidor sin columnas aplicadas
- GIVEN una BD sin `xp_total`
- WHEN la app consulta el progreso
- THEN muestra Nivel 1 sin fallar

### Requirement: Animación de XP nueva al volver al menú (HU-081)
Al cargar el menú principal con XP no vista, la barra MUST animarse desde el XP anterior hasta el actual, mostrando subida de nivel si cruza un umbral, y después el cliente MUST marcarla como vista. Sin XP no vista MUST NOT animarse.

#### Scenario: Animación tras completar misión
- GIVEN un solucionador con 100 XP vistos que ganó 130 XP sin ver
- WHEN vuelve al menú principal
- THEN la barra anima de 100 a 230 XP y al terminar la XP queda marcada como vista

#### Scenario: Cruce de umbral
- GIVEN 150 XP vistos y 100 XP nuevos
- WHEN vuelve al menú
- THEN la animación llena la barra del Nivel 1, muestra la subida a Nivel 2 y termina en 50 / 300

#### Scenario: Sin repetir
- GIVEN toda la XP marcada como vista
- WHEN el usuario regresa al menú otra vez (o desde otro dispositivo)
- THEN la barra aparece estática, sin animación

#### Scenario: Backfill retroactivo
- GIVEN participaciones verificadas antes de la migración
- WHEN se ejecuta el backfill
- THEN la XP se suma con eventos ya vistos, sin animación ni notificaciones

#### Scenario: Fallo al marcar como vista por falta de conexión
- GIVEN una animación terminada sin conexión
- WHEN falla el marcado como vista
- THEN la app no se cierra ni muestra error bloqueante y la animación podrá repetirse en la siguiente carga

### Requirement: XP protegida contra escritura del cliente
El cliente (rol `authenticated`/`anon`) MUST NOT poder modificar `xp_total` directamente; solo el servidor MAY cambiarlo.

#### Scenario: UPDATE directo rechazado
- GIVEN un usuario autenticado
- WHEN ejecuta `UPDATE profiles SET xp_total = 99999` sobre su fila
- THEN la operación es rechazada y `xp_total` no cambia

#### Scenario: Progreso sin conexión
- GIVEN el dispositivo sin conexión
- WHEN se solicita el progreso
- THEN la capa de dominio devuelve `Result.failure` y la UI conserva el último valor o muestra Nivel 1 sin animar
