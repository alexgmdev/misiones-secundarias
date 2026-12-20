# Tasks: Reportes, seguridad y cuenta (HU-012, HU-073, HU-074, HU-098, HU-099, HU-103, HU-123)

Tamaños: **S** (<1 h), **M** (1-3 h), **L** (>3 h). Base de código: `app/src/main/java/com/groovycow/misionessecundarias/` (abreviado `…/`); tests en `app/src/test/java/com/groovycow/misionessecundarias/` (`T/`); SQL en `supabase/changes/` (`SQL/`, fecha real `2026-12-XX` al crearlos).

Reglas globales: TDD estricto (RED -> GREEN -> REFACTOR) con `./gradlew :app:testDebugUnitTest`; en cada grupo las tareas RED/GREEN van primero y la UI/cableado después. KDoc en español en toda API pública y textos de usuario en español con tildes; `ktlintCheck` y `detekt` en verde antes de cada commit; CI (`ktlintCheck -> detekt -> testDebugUnitTest -> assembleDebug`) al abrir cada PR. Sin pruebas Compose en JVM: lo visual se cubre en la matriz manual (Z). SQL con la convención del equipo (D1): `01_verificacion_previa` / `02_migracion` / `03_verificacion_posterior` / `04_rollback`, espejo en `supabase/schema.sql`; los aplica el tech lead.

Trazabilidad (specs en `specs/<capability>/spec.md`): **CSC** = `cierre-sesion-confirmado` (HU-123), **RU** = `reportes-usuario` (HU-098/099), **SR** = `seguimiento-reportes` (HU-103), **AM** = `abandono-mision` (HU-074), **AP** = `alerta-panico` (HU-073), **DC** = `desactivacion-cuenta` (HU-012). Decisiones: D1..D18 de `design.md` (= `plan.md` v3).

## Flujo de commits (David commitea a mano, un commit por HU)

- Los archivos **nuevos** de cada HU van solo en su commit.
- Los archivos **compartidos** se listan por grupo; usar `git add -p` para que cada commit lleve solo los hunks de su HU.
- Cada grupo termina con el mensaje de commit sugerido y la lista de archivos.
- No se hace commit desde las tareas; marcar `[x]` al terminar.

Matriz de archivos compartidos entre HU:

| Archivo | HU que lo tocan |
|---------|-----------------|
| `ui/navigation/AppNavigation.kt` | HU-123 (A), HU-103 (D), HU-074 (E), HU-012 (G) |
| `ui/settings/SettingsScreen.kt` | HU-123 (A), HU-103 (D), HU-012 (G) |
| `ui/moderation/ModerationReportsScreen.kt` | HU-123 (A), HU-073 (F) |
| `domain/repository/ModerationRepository.kt`, `data/repository/ModerationRepositoryImpl.kt` (+ fakes en `T/`) | HU-098 (B), HU-103 (D), HU-012 (G) |
| `ui/missions/live/ProgressSignalSections.kt` (`SolverLiveActions`), `ui/applications/MyApplicationsScreen.kt` | HU-074 (E), HU-073 (F) |
| `di/*Module.kt` | todos los grupos (solo registros nuevos) |
| `supabase/schema.sql` | HU-098 (B), HU-103 (D), HU-074 (E), HU-073 (F), HU-012 (G) |

## PR A: HU-123 Cierre de sesión confirmado (sin BD)

> En implementación en paralelo por otro agente; el orquestador marcará las tareas.

Archivos que toca (nuevos): `…/ui/components/SignOutConfirmDialog.kt`, `…/ui/moderation/ModeratorSignOutViewModel.kt`, `T/ui/moderation/ModeratorSignOutViewModelTest.kt`.
Compartidos: `…/ui/admin/AdminPanelScreen.kt`, `…/ui/moderation/ModerationReportsScreen.kt` (ssxm11), `…/ui/settings/SettingsScreen.kt`, `…/ui/navigation/AppNavigation.kt`, `…/di/` (registro del VM).

- [x] A.1 (M) RED `T/ui/moderation/ModeratorSignOutViewModelTest.kt`: `requestSignOut` muestra confirmación sin llamar a `SignOutUseCase`; `dismiss` la oculta sin llamar; `confirm` llama una vez y emite `SignedOut`; doble `confirm` mientras `isSigningOut` no duplica; `dismiss` ignorado mientras cierra; fallo → error "No fue posible cerrar sesión. Intenta de nuevo." y sin evento. GREEN `ui/moderation/ModeratorSignOutViewModel.kt` + `ModeratorSignOutUiState`/`ModeratorSignOutEvent`. [CSC Mostrar confirmación, Cancelar, Doble toque mientras cierra, Cierre de sesión confirmado, Error al cerrar sesión de moderación; D18]
- [x] A.2 (S) `ui/components/SignOutConfirmDialog.kt`: `AlertDialog` sin estado con `title`/`message` parametrizables (constantes "¿Cerrar sesión?" / "Tendrás que volver a iniciar sesión para usar la app." y "¿Cerrar sesión de moderación?" / "Se cerrará el acceso al panel de moderación en este dispositivo."), botones "Cerrar sesión"/"Cancelar", `isLoading` deshabilita ambos. [CSC Ventana de confirmación de moderación, Confirmación en Ajustes]
- [x] A.3 (M) `AdminPanelScreen` y `ModerationReportsScreen` (implementado como `TextButton` "Salir", porque no hay material-icons-extended, y el error se muestra en un `AlertDialog`, igual que en Ajustes): ícono "Cerrar sesión" en la `TopAppBar`, diálogo de moderación, callback `onSignedOut`, error en `Snackbar`. [CSC Ícono visible para el moderador, Mostrar confirmación]
- [x] A.4 (S) `AppNavigation`: `onSignedOut` de ambas pantallas → `Login` limpiando el back stack manual (Atrás no vuelve al panel). [CSC Cierre de sesión confirmado, Atrás tras cerrar sesión]
- [x] A.5 (S) `SettingsScreen`: el botón "Cerrar sesión" abre `SignOutConfirmDialog` (textos por defecto); confirmar ejecuta el flujo actual (Welcome + "Sesión cerrada correctamente"). [CSC Confirmar desde Ajustes, Cancelar desde Ajustes]
- [x] A.6 (S) `di/`: registrar `ModeratorSignOutViewModel`.
- [ ] A.7 (S) Manual: los 9 escenarios CSC en dispositivo con cuenta de moderador y de usuario.
- [ ] A.8 (S) **Coordinación**: avisar a ssxm11 (íconos en `AdminPanelScreen`/`ModerationReportsScreen`).
- [ ] A.9 (S) Commit manual `feat(HU-123): confirma el cierre de sesión de moderación y de Ajustes`, push, CI verde y PR a `develop`.

## PR B: HU-098 Reportar misión

Requiere en Supabase: hu098 aplicado (para pruebas en dispositivo; las unitarias no lo necesitan).

Archivos que toca (nuevos): `SQL/2026-12-XX_hu098_01_verificacion_previa.sql`, `…_02_migracion.sql`, `…_03_verificacion_posterior.sql`, `…_04_rollback.sql`; `…/domain/model/Report.kt`, `…/domain/validation/ReportValidator.kt`, `…/domain/usecase/SubmitReportUseCase.kt`, `…/ui/reports/ReportSheet.kt`, `…/ui/reports/ReportViewModel.kt`, `T/domain/validation/ReportValidatorTest.kt`, `T/domain/model/ReportReasonTest.kt`, `T/domain/usecase/SubmitReportUseCaseTest.kt`, `T/ui/reports/ReportViewModelTest.kt`.
Compartidos: `…/domain/repository/ModerationRepository.kt`, `…/data/repository/ModerationRepositoryImpl.kt` (+ fakes/mocks existentes de `ModerationRepository` en `T/`), `…/ui/missions/MissionDetailScreen.kt` (Alex), `…/ui/navigation/AppNavigation.kt` (solo si la hoja se superpone allí), `…/di/`, `supabase/schema.sql`.

- [x] B.1 (M) RED `T/domain/validation/ReportValidatorTest.kt` y `T/domain/model/ReportReasonTest.kt`: sin motivo → "Selecciona un motivo"; "Otro" con 9 caracteres (trim) → "Describe el motivo (mínimo 10 caracteres)"; "Otro" con 10 → válido; 501 caracteres con cualquier motivo → "La descripción no puede superar 500 caracteres"; motivo distinto de "Otro" sin descripción → válido; `forTarget` devuelve los 5 motivos de misión/usuario en orden; `isHighPriority` solo en Actividad peligrosa, Comportamiento peligroso y Acoso. GREEN `domain/model/Report.kt` (`ReportTarget`, `ReportReason`, `NewReport`) + `ReportValidator`. [RU Motivos de misión, Motivos de usuario, Sin motivo, "Otro" sin descripción suficiente, Descripción demasiado larga, Motivo distinto de "Otro" sin descripción; D2, D3]
- [x] B.2 (M) RED `T/domain/usecase/SubmitReportUseCaseTest.kt`: validación fallida no llama al repositorio (`coVerify(exactly = 0)`); éxito delega `submitReport` con la descripción recortada; `IllegalStateException` del repositorio ("Ya tienes un reporte abierto sobre esto", "No puedes reportarte a ti mismo", "No puedes reportar tu propia misión", "Lo que intentas reportar ya no está disponible") se propaga en `Result.failure`; `CancellationException` relanzada. GREEN `SubmitReportUseCase`. [RU Envío exitoso de reporte de misión, Reporte duplicado abierto, Destino inexistente]
- [x] B.3 (M) RED prueba pura del mapeo de errores del RPC en `ModerationRepositoryImpl` (mensaje de negocio de `RAISE` → `IllegalStateException` con el mismo texto; `23505` → "Ya tienes un reporte abierto sobre esto"; otro → error genérico). GREEN `ModerationRepository.submitReport(report)` + impl (`rpc("submit_moderation_report", …)`, `target_type` 'Misión'/'Usuario', `target_id` UUID); actualizar fakes existentes. [RU Reporte duplicado abierto, Error del servidor; D4]
- [x] B.4 (M) RED `T/ui/reports/ReportViewModelTest.kt`: selección de motivo, errores por campo sin llamar al caso de uso, `isSubmitting` evita doble envío, éxito emite `Sent` con "Reporte enviado. Moderación lo revisará pronto.", error de negocio y "Sin conexión. Intenta de nuevo" conservan motivo y descripción, fallback "No fue posible enviar el reporte. Intenta de nuevo.". GREEN `ReportViewModel` + `ReportUiState`. [RU Envío exitoso, Sin conexión, Error del servidor]
- [x] B.5 (M) SQL hu098 `01`–`04` (D1, D4): `01` lista duplicados abiertos existentes y valida el CHECK de `target_type`; `02` índice único parcial `moderation_reports_open_unique` + `submit_moderation_report` `SECURITY DEFINER` (valida destino, autorreporte, misión propia, D3, prioridad, `is_active_account()`), `REVOKE`/`GRANT EXECUTE TO authenticated`; `03` verifica firma, `prosecdef`, `search_path`, privilegios (anon = false) e índice; `04` revierte. Espejo en `schema.sql`. [RU Reglas de negocio en el servidor, Prioridad alta por peligro, Nuevo reporte tras resolución]
- [x] B.6 (L) `ui/reports/ReportSheet.kt` (`ModalBottomSheet`, familia B): título según destino, motivos de selección única, campo "Describe lo que pasó" con contador /500, botón "Enviar reporte" con carga, errores por campo. [RU Formulario de reporte]
- [x] B.7 (M) `MissionDetailScreen`: menú ⋮ en la `TopAppBar` con "Reportar misión", oculto si el usuario es el publicador; abre `ReportSheet(ReportTarget.Mission(id))`; aviso de éxito en `Snackbar`. [RU Opción visible para terceros, Opción oculta para el publicador; D5]
- [x] B.8 (S) `di/`: registrar `SubmitReportUseCase` y `ReportViewModel`.
- [ ] B.9 (S) Manual: escenarios RU de misión con hu098 aplicado (incluye verificar el reporte en `ModerationReportsScreen` y el duplicado).
- [ ] B.10 (S) **Coordinación**: avisar a Alex (menú ⋮ en `MissionDetailScreen`) y entregar hu098 al tech lead.
- [ ] B.11 (S) Commit manual `feat(HU-098): permite reportar una misión sospechosa`, push, CI verde y PR a `develop`.

## PR C: HU-099 Reportar usuario (sin BD nueva)

Depende de PR B (reutiliza `ReportSheet`, caso de uso y RPC).

Archivos que toca (nuevos): `T/ui/reports/ReportViewModelUserTargetTest.kt` (o casos nuevos en `ReportViewModelTest`).
Compartidos: `…/ui/profile/publicprofile/PublicProfileSheet.kt` (propio, de `perfil-configuracion`), su ViewModel si expone `isOwnProfile`.

- [x] C.1 (S) RED casos de `ReportViewModel` con `ReportTarget.User`: motivos de usuario, envío con `target_type 'Usuario'` y el UUID del perfil; RED/GREEN en el VM de `PublicProfileSheet` de `isOwnProfile` (comparando con el usuario de la sesión). [RU Motivos de usuario, Reporte de usuario ofensivo, Opción oculta en el perfil propio]
- [x] C.2 (M) `PublicProfileSheet`: opción "Reportar usuario" (oculta si `isOwnProfile`) que abre `ReportSheet(ReportTarget.User(id))`. [RU Opción visible en el perfil de otro miembro, Opción oculta en el perfil propio; D5]
- [ ] C.3 (S) Manual: escenarios RU de usuario (incluye "No puedes reportarte a ti mismo" por llamada directa en el SQL Editor).
- [ ] C.4 (S) Commit manual `feat(HU-099): permite reportar a un usuario desde su perfil`, push, CI verde y PR a `develop`.

## PR D: HU-103 Mis reportes

Requiere en Supabase: hu103 aplicado.

Archivos que toca (nuevos): `SQL/2026-12-XX_hu103_01…04_*.sql`, `…/domain/model/MyReport.kt` (+ `PublicReportStatus`), `…/domain/usecase/GetMyReportsUseCase.kt`, `…/ui/reports/MyReportsScreen.kt`, `…/ui/reports/MyReportsViewModel.kt`, `T/domain/model/PublicReportStatusTest.kt`, `T/domain/usecase/GetMyReportsUseCaseTest.kt`, `T/ui/reports/MyReportsViewModelTest.kt`.
Compartidos: `…/domain/repository/ModerationRepository.kt`, `…/data/repository/ModerationRepositoryImpl.kt` (+ fakes), `…/ui/settings/SettingsScreen.kt`, `…/ui/navigation/AppNavigation.kt`, `…/di/`, `supabase/schema.sql`.

- [x] D.1 (S) RED `T/domain/model/PublicReportStatusTest.kt`: Pendiente → "Recibido", En revisión → "En revisión por moderación", Resuelto y Desestimado → "Resuelto", valor desconocido → "Recibido". GREEN `MyReport.kt`. [SR Reporte pendiente, Reporte desestimado, Reporte resuelto, Consultar reporte en revisión; D7]
- [x] D.2 (M) RED `T/domain/usecase/GetMyReportsUseCaseTest.kt`: ordena por `createdAt` desc, lista vacía, error del repositorio en `Result.failure`, `CancellationException`. GREEN `GetMyReportsUseCase` + `ModerationRepository.getMyReports()` (`rpc("get_my_reports")`, DTO privado solo con las 6 columnas); actualizar fakes. [SR Orden por fecha, Sin reportes, Contrato del RPC]
- [x] D.3 (M) RED `T/ui/reports/MyReportsViewModelTest.kt`: carga inicial, vacío ("Aún no has enviado reportes"), error "Sin conexión. Intenta de nuevo" con reintento, `refresh()` refleja cambio de estado. GREEN `MyReportsViewModel` + `MyReportsUiState`. [SR Sin reportes, Sin conexión, Reintento exitoso, Cambio de estado reflejado]
- [x] D.4 (M) SQL hu103 `01`–`04`: `get_my_reports()` `SECURITY DEFINER` (filtro `reporter_id = auth.uid()`, `is_active_account()`, `target_label` con `COALESCE`, `public_status` mapeado, nunca `priority`/sanciones), `REVOKE`/`GRANT`; `03` verifica el tipo de retorno exacto y privilegios. Espejo en `schema.sql`. [SR Solo reportes propios, Usuario sancionado, Contrato del RPC; D6]
- [x] D.5 (L) `ui/reports/MyReportsScreen.kt` (familia B): tarjetas con tipo, destino, motivo, fecha y chip de estado; vacío, error con "Reintentar", pull-to-refresh. [SR Lista de reportes propios, Estado vacío]
- [x] D.6 (S) `SettingsScreen`: opción "Mis reportes" en "Seguridad" (param `onOpenMyReports`); `AppNavigation`: destino `MyReports` con `BackHandler` a Ajustes; `di/`. [SR Abrir la vista]
- [ ] D.7 (S) Manual: escenarios SR (pasar un reporte a "En revisión" desde la cola y ver la etiqueta y la campana).
- [ ] D.8 (S) Commit manual `feat(HU-103): muestra el seguimiento de mis reportes`, push, CI verde y PR a `develop`.

## PR E: HU-074 Abandonar misión

Requiere en Supabase: inspección previa + hu074 aplicado.

Archivos que toca (nuevos): `SQL/2026-12-XX_hu074_01…04_*.sql`, `…/domain/usecase/AbandonMissionUseCase.kt`, `…/ui/missions/live/AbandonMissionViewModel.kt`, `T/domain/usecase/AbandonMissionUseCaseTest.kt`, `T/ui/missions/live/AbandonMissionViewModelTest.kt`.
Compartidos: `…/domain/repository/ApplicationRepository.kt`, `…/data/repository/ApplicationRepositoryImpl.kt` (+ fakes), `…/ui/missions/live/ProgressSignalSections.kt` (`SolverLiveActions`, Jojhan), `…/ui/applications/MyApplicationsScreen.kt`, `…/ui/navigation/AppNavigation.kt`, `…/di/`, `supabase/schema.sql`.

- [x] E.1 (S) **Inspección de la BD real (David)**: ejecutar en el SQL Editor (solo lectura) las 4 consultas de `plan.md` §5 (CHECK de `applications`, `enforce_application_client_write`, grants por columna de `authenticated`, `resolve_mission_surrender`) y pegar el resultado en el PR/engram. Bloquea E.5. [D8, D9; Open Questions]
- [x] E.2 (M) RED `T/domain/usecase/AbandonMissionUseCaseTest.kt`: éxito delega `abandonMission(applicationId)`; `IllegalStateException("Solo puedes abandonar una misión en progreso")` y `("Esta postulación no te pertenece")` en `Result.failure`; red; `CancellationException`. GREEN `AbandonMissionUseCase` + `ApplicationRepository.abandonMission` (`rpc("abandon_mission")` con mapeo de errores); actualizar fakes. [AM Misión fuera de ejecución, Postulación ajena, Ya abandonada]
- [x] E.3 (M) RED `T/ui/missions/live/AbandonMissionViewModelTest.kt`: `request` muestra diálogo; `dismiss` no llama al caso de uso; `confirm` llama una vez (doble toque ignorado) y emite `LeftMission`; fallo → "Sin conexión. Intenta de nuevo" / mensaje de negocio / "No fue posible abandonar la misión. Intenta de nuevo." sin evento. GREEN `AbandonMissionViewModel`. [AM Mostrar advertencia, Cancelar el abandono, Doble toque, Retiro voluntario, Sin conexión, Error del servidor; D10]
- [x] E.4 (S) RED (si aplica) prueba de que `GetLivePanelParticipantsUseCase` excluye `Abandonado` (ya filtra `Aceptado`: la prueba documenta la invariante). [AM Panel del publicador; D9]
- [x] E.5 (L) SQL hu074 `01`–`04` con los datos de E.1: preflight que compara CHECK, trigger y grants con lo inspeccionado; CHECK reconstruido con la lista real + `'Abandonado'` (incluye `'Cancelada por moderación'`); tabla `mission_abandonments` + RLS + `active_account_required_mission_abandonments`; `abandon_mission` `SECURITY DEFINER` (FOR UPDATE, validaciones, update, registro, notificación "{apodo} abandonó la misión «{título}»"); `03` verifica que los grants de `applications` que comprueban hu048/hu067/hu068 no cambiaron; `04` restaura el CHECK original (aborta si hay filas `Abandonado`). Espejo en `schema.sql` (documentar también lo no versionado observado). [AM Registro de la hora, Publicador notificado, Sin permisos tras abandonar, Reglas de negocio en el servidor; D8]
- [x] E.6 (M) `SolverLiveActions`: botón "Abandonar misión" (`AlertCoral`) solo con `Aceptado` + `En progreso`, diálogo "¿Abandonar la misión?" con "Dejarás de participar en «{título}». El publicador será notificado y no podrás volver a unirte.", parámetro opcional `onLeftMission: () -> Unit = {}`; `MyApplicationsScreen` lo propaga. [AM Botón visible en ejecución, Botón oculto fuera de ejecución, Mostrar advertencia]
- [x] E.7 (S) `AppNavigation`: `onLeftMission` → `MainMenu` con aviso "Abandonaste la misión"; `di/`. [AM Retiro voluntario de misión en curso]
- [ ] E.8 (S) Manual con dos dispositivos: abandono, desaparición del avatar en el panel, campana del publicador, voto de rendición con un participante menos.
- [ ] E.9 (S) **Coordinación**: Jojhan (`SolverLiveActions`, efecto en la rendición), Alex (¿strike tras abandonar? hu068), tech lead (hu074 + diferencias de `applications` respecto a `schema.sql`).
- [ ] E.10 (S) Commit manual `feat(HU-074): permite abandonar una misión en progreso`, push, CI verde y PR a `develop`.

## PR F: HU-073 Botón de pánico

Requiere en Supabase: hu073 aplicado. Comparte vista con E (`SolverLiveActions`).

Archivos que toca (nuevos): `SQL/2026-12-XX_hu073_01…04_*.sql`, `…/domain/model/{PanicAlert,GeoPoint}.kt`, `…/domain/repository/{EmergencyRepository,LocationProvider}.kt`, `…/data/repository/EmergencyRepositoryImpl.kt`, `…/data/location/FusedLocationProvider.kt`, `…/domain/usecase/{SendPanicAlert,GetPanicAlerts}UseCase.kt`, `…/ui/safety/PanicButton.kt`, `…/ui/safety/PanicViewModel.kt`, `…/ui/moderation/PanicAlertsViewModel.kt`, `T/domain/usecase/SendPanicAlertUseCaseTest.kt`, `T/domain/usecase/GetPanicAlertsUseCaseTest.kt`, `T/ui/safety/PanicViewModelTest.kt`, `T/ui/moderation/PanicAlertsViewModelTest.kt`.
Compartidos: `…/ui/missions/live/ProgressSignalSections.kt` (Jojhan), `…/ui/missions/live/LiveMissionPanelScreen.kt` (Alex/Jojhan), `…/ui/moderation/ModerationReportsScreen.kt` (ssxm11), `gradle/libs.versions.toml`, `app/build.gradle.kts`, `AndroidManifest.xml` (solo si falta el permiso de ubicación), `…/di/`, `supabase/schema.sql`.

- [x] F.1 (M) RED `T/domain/usecase/SendPanicAlertUseCaseTest.kt`: con ubicación envía coordenadas; `LocationProvider` devuelve `null` → envía sin coordenadas; proveedor que no responde → a los 5 s (tiempo virtual) envía sin coordenadas; error del repositorio en `Result.failure`; `CancellationException`. GREEN modelos, interfaces y `SendPanicAlertUseCase` (`withTimeoutOrNull(5_000)`). [AP Con ubicación, Sin permiso de ubicación, Timeout de ubicación; D16]
- [x] F.2 (M) RED `T/ui/safety/PanicViewModelTest.kt`: `request` muestra "¿Enviar alerta de emergencia?"; `dismiss` no llama ni pide ubicación; `confirm` envía una vez y muestra "Alerta enviada. Moderación fue notificada."; fallo → "No se pudo enviar la alerta" con `canRetry`; `retry` reenvía sin reconfirmar; mensaje de negocio ("La misión no está en progreso") sin reintento. GREEN `PanicViewModel`. [AP Cancelar, Activación de botón de emergencia, Error de red, Reintento exitoso, Misión no en progreso; D17]
- [x] F.3 (M) RED `T/domain/usecase/GetPanicAlertsUseCaseTest.kt` y `T/ui/moderation/PanicAlertsViewModelTest.kt`: orden más reciente primero, sin alertas → sección oculta, alerta sin ubicación → "Ubicación no disponible". GREEN `GetPanicAlertsUseCase`, `PanicAlertsViewModel`, `EmergencyRepositoryImpl` (`rpc("send_panic_alert")`, `rpc("get_open_panic_alerts")`, mapeo de errores). [AP Ver alerta abierta, Alerta sin ubicación; D15]
- [x] F.4 (M) SQL hu073 `01`–`04`: tabla `mission_panic_alerts` (CHECKs, índice) + RLS (SELECT solo `moderator`, sin escritura de clientes) + `active_account_required_mission_panic_alerts`; `send_panic_alert` (participante `Aceptado` o publicador, `En progreso`, `is_active_account()`, notificación "{apodo} activó el botón de pánico en «{título}»" a cada `moderator`) y `get_open_panic_alerts` (solo `moderator`); `03` verifica RLS, políticas y privilegios. Espejo en `schema.sql`. [AP Moderadores notificados, Solo moderadores leen alertas, No participante, Misión no en progreso; D15]
- [x] F.5 (M) `data/location/FusedLocationProvider.kt` + dependencia `play-services-location` en `libs.versions.toml`/`build.gradle.kts`: `null` sin permiso (`ACCESS_FINE/COARSE_LOCATION` no concedidos) o sin señal; sin pedir permiso desde aquí. `di/`. [AP Sin permiso de ubicación; D16]
- [x] F.6 (L) `ui/safety/PanicButton.kt`: FAB coral "Pánico", diálogo de un toque, `Snackbar` de éxito y error con "Reintentar". Integrar en `SolverLiveActions` y `LiveMissionPanelScreen` solo con misión `En progreso` (parámetro opcional). [AP Solucionador en ejecución, Publicador en ejecución, Misión no iniciada]
- [x] F.7 (M) `ModerationReportsScreen`: sección destacada "Alertas de emergencia" (oculta sin alertas) con usuario, misión, hora y coordenadas o "Ubicación no disponible". [AP Ver alerta abierta, Alerta sin ubicación]
- [ ] F.8 (S) Manual: con y sin permiso de ubicación, modo avión (reintento), campana de dos moderadores, sección en la cola.
- [ ] F.9 (S) **Coordinación**: Jojhan y Alex (botón en sus vistas), ssxm11 (sección de alertas; marcar `Atendida` queda pendiente).
- [ ] F.10 (S) Commit manual `feat(HU-073): agrega el botón de pánico durante la misión`, push, CI verde y PR a `develop`.

## PR G: HU-012 Desactivación de cuenta

Requiere en Supabase: hu012 aplicado. Va al final porque modifica `is_active_account()` (global).

Archivos que toca (nuevos): `SQL/2026-12-XX_hu012_01…04_*.sql`, `…/domain/model/AccountStatus.kt`, `…/domain/usecase/{GetAccountStatus,DeactivateAccount}UseCase.kt`, `…/ui/settings/DeactivateAccountDialog.kt`, `…/ui/settings/DeactivateAccountViewModel.kt`, `…/ui/moderation/ModeratorDeactivateAccountAction.kt` (+ VM), `T/domain/model/AccountStatusTest.kt`, `T/domain/usecase/GetAccountStatusUseCaseTest.kt`, `T/domain/usecase/DeactivateAccountUseCaseTest.kt`, `T/ui/settings/DeactivateAccountViewModelTest.kt`, `T/ui/moderation/ModeratorDeactivateAccountViewModelTest.kt`.
Compartidos: `…/domain/repository/AccountAccessRepository.kt`, `…/data/repository/AccountAccessRepositoryImpl.kt` (ssxm11), `…/domain/usecase/GetMyAccountStatusUseCase.kt`, `…/domain/repository/ProfileRepository.kt`, `…/data/repository/ProfileRepositoryImpl.kt`, `…/domain/repository/ModerationRepository.kt`, `…/data/repository/ModerationRepositoryImpl.kt`, `…/ui/auth/SessionViewModel.kt`, `…/ui/navigation/AppNavigation.kt`, `…/ui/settings/SettingsScreen.kt`, `…/ui/moderation/ReportedUserDetailScreen.kt` (ssxm11), fakes en `T/`, `…/di/`, `supabase/schema.sql`.

- [x] G.1 (S) RED `T/domain/model/AccountStatusTest.kt` y `T/domain/usecase/GetAccountStatusUseCaseTest.kt`: "Activa"/"Suspendida"/"Desactivada" → enum; desconocido → `ACTIVA`. **No regresión**: las pruebas existentes de `GetMyAccountStatusUseCase` pasan sin cambios y `DESACTIVADA` → `false`. GREEN `AccountStatus`, `GetAccountStatusUseCase`, `GetMyAccountStatusUseCase` delegando. [DC Cuenta suspendida, Cuenta activa; D11]
- [x] G.2 (L) RED `T/domain/usecase/DeactivateAccountUseCaseTest.kt`: vacía → "Este campo es obligatorio" sin backend; `InvalidCredentials` en la reautenticación → "La contraseña actual es incorrecta" sin RPC; éxito con `coVerifyOrder { signIn; deleteMyPhoto; deactivateMyAccount; signOut }`; fallo de `deleteMyPhoto` ignorado; `IllegalStateException("No puedes desactivar tu cuenta mientras tengas misiones en progreso")` sin `signOut`; red; `CancellationException`. GREEN `DeactivateAccountUseCase`, `AccountAccessRepository.deactivateMyAccount()`, `ProfileRepository.deleteMyPhoto()`; actualizar fakes. [DC Contraseña vacía, Contraseña incorrecta, Misión activa, Participación activa, Confirmación de desactivación, Fallo al borrar la foto; D12, D14]
- [x] G.3 (M) RED `T/ui/settings/DeactivateAccountViewModelTest.kt`: diálogo, cancelar sin llamadas, doble toque, éxito emite `Deactivated`, errores ("Sin conexión. Intenta de nuevo", "No fue posible desactivar la cuenta. Intenta de nuevo.") sin cerrar sesión. GREEN `DeactivateAccountViewModel`. [DC Cancelar, Sin conexión, Error del servidor]
- [x] G.4 (M) RED casos nuevos en `T/ui/auth/SessionViewModelTest.kt`: `DESACTIVADA` en `checkAccountAccess` y `refreshAccountAccess` → `signOut` + destino Login con "Esta cuenta está desactivada", nunca `AccountAppeal`; `SUSPENDIDA` → apelación y `ACTIVA` → menú (no regresión). GREEN `SessionViewModel`. [DC Login posterior, Volver a la app, Cuenta suspendida, Cuenta activa; D13]
- [x] G.5 (M) RED `T/ui/moderation/ModeratorDeactivateAccountViewModelTest.kt`: motivo vacío → "El motivo es obligatorio" sin backend; éxito → "Cuenta desactivada"; "Solo moderación puede desactivar cuentas" propagado. GREEN VM + `ModerationRepository.deactivateReportedUser(reportId, reason)`. [DC Moderador desactiva una cuenta, Motivo vacío, Usuario sin rol de moderador]
- [x] G.6 (L) SQL hu012 `01`–`04`: `01` guarda `pg_get_functiondef` de `is_active_account` y `get_my_account_status`; `02` tabla `account_deactivations` + RLS + `active_account_required_account_deactivations`, `CREATE OR REPLACE` de ambas funciones (compatibles), `deactivate_account_internal` (sin grant), `deactivate_my_account` (bloqueo `En progreso`), `moderator_deactivate_account` (rol, reporte `Usuario` → `Resuelto`, sanción `'Desactivación de cuenta'`, auditoría), política `avatars_delete_own`; `03` **no regresión** de `is_active_account()` (activa = true, suspendida = false, desactivada = false), privilegios (interna sin EXECUTE para clientes) y políticas; `04` restaura las definiciones originales. Espejo en `schema.sql`. [DC Token vigente tras desactivar, Historial anonimizado, Desactivación sin bloqueo por misiones, Reglas; D11, D12, D14]
- [x] G.7 (L) `ui/settings/DeactivateAccountDialog.kt`: título "¿Desactivar tu cuenta?", mensaje de advertencia de la spec, "Contraseña actual" con Mostrar/Ocultar, "Desactivar cuenta"/"Cancelar". `SettingsScreen`: opción "Eliminar / Desactivar cuenta" en "Cuenta". [DC Opción visible, Advertencia y contraseña actual]
- [x] G.8 (M) `ReportedUserDetailScreen`: acción "Desactivar cuenta" (diálogo "¿Desactivar la cuenta de {apodo}?" con "Motivo" obligatorio, sin contraseña). [DC Desactivación por moderador]
- [x] G.9 (S) `AppNavigation`: `Deactivated` → Welcome con "Tu cuenta fue desactivada"; rama `DESACTIVADA` → Login con "Esta cuenta está desactivada"; `di/`. [DC Confirmación de desactivación, Login posterior]
- [ ] G.10 (S) Manual: desactivación propia (con y sin misión en progreso, contraseña incorrecta), anonimización vista por terceros, login posterior, desactivación por moderador con la app del usuario en segundo plano, cuenta suspendida sigue yendo a la apelación.
- [ ] G.11 (S) **Coordinación**: ssxm11 (`is_active_account`, `get_my_account_status`, `AccountAccessRepository`, acción en `ReportedUserDetailScreen`); tech lead (hu012 al final, con su `03`).
- [ ] G.12 (S) Commit manual `feat(HU-012): permite desactivar la cuenta desde Ajustes o por moderación`, push, CI verde y PR a `develop`.

## Cierre

- [ ] Z.1 (M) Matriz de pruebas en dispositivo con todos los SQL aplicados (dos dispositivos para abandono y pánico; permisos de ubicación; campana; cuentas activa/suspendida/desactivada). Anotar resultados en el PR o en `design.md`.
- [ ] Z.2 (S) Checklist manual de Gherkin por spec: CSC (9), RU (20), SR (13), AM (15), AP (16), DC (20); marcar las que pasen.
- [ ] Z.3 (S) Ejecutar localmente los 4 pasos de CI (`ktlintCheck`, `detekt`, `testDebugUnitTest`, `assembleDebug`) sobre la rama integrada.
- [ ] Z.4 (S) Avisos al equipo: tablas sin `active_account_required_*`, `applications` no versionado en `schema.sql`, `admin` vs `moderator`, avisos al denunciante en `suspend_reported_user`/"Desestimado", acción "Atendida" del pánico.
- [ ] Z.5 (M) `/sdd-verify reportes-seguridad-cuenta` contra specs, design y tasks; tratar CRITICAL antes de mergear.
- [ ] Z.6 (S) Cerrar HU-012, 073, 074, 098, 099, 103 y 123 al mergear a `develop`; luego `/sdd-archive`.
