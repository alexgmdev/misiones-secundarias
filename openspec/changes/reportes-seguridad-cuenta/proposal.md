# Proposal: Reportes, seguridad y cuenta (HU-012, HU-073, HU-074, HU-098, HU-099, HU-103, HU-123)

## Intent

Develop (@ `30ad955`) trajo la cola de moderación (`moderation_reports`), notificaciones en la app (`user_notifications`), suspensión de cuentas (`is_active_account()`, `get_my_account_status()`), la vista en vivo del solucionador (`SolverLiveActions`) y el panel del publicador. Faltan las piezas del lado del usuario: **crear** reportes y seguirlos, retirarse de una misión en curso, pedir ayuda en una emergencia, desactivar la cuenta y cerrar sesión con confirmación (también como moderador). Este change formaliza `plan.md` v3 (D1..D18, todas confirmadas) reutilizando lo que ya existe y con extensiones mínimas y compatibles al código del equipo.

## Scope

### In Scope
- **HU-123:** ícono "Cerrar sesión" en la `TopAppBar` de `AdminPanelScreen` y `ModerationReportsScreen` con `SignOutConfirmDialog` compartido; destino **Login**. La misma confirmación se agrega al botón "Cerrar sesión" de Ajustes, que conserva su destino (Welcome con "Sesión cerrada correctamente").
- **HU-098:** "Reportar misión" desde el menú ⋮ de `MissionDetailScreen` (oculto para el publicador). Hoja `ReportSheet` con catálogo fijo de motivos (D2) y descripción obligatoria si el motivo es "Otro" (10–500). RPC `submit_moderation_report` (valida destino, autorreporte, duplicado abierto y asigna prioridad).
- **HU-099:** "Reportar usuario" en `PublicProfileSheet` (oculto en el perfil propio), reutilizando `ReportSheet` y el RPC.
- **HU-103:** pantalla "Mis reportes" desde Ajustes → Seguridad; RPC `get_my_reports()` con estado público (Recibido · En revisión por moderación · Resuelto) sin prioridad, sanciones ni datos del denunciado.
- **HU-074:** "Abandonar misión" en `SolverLiveActions` con advertencia; estado nuevo `Abandonado` en `applications` (CHECK reconstruido con la lista completa, incluido `'Cancelada por moderación'`), tabla `mission_abandonments`, RPC `abandon_mission` que notifica al publicador. El avatar desaparece del panel (filtro `Aceptado` existente).
- **HU-073:** botón de pánico en `SolverLiveActions` y `LiveMissionPanelScreen` (misión `En progreso`); tabla `mission_panic_alerts`, RPC `send_panic_alert` con ubicación opcional (`LocationProvider`, timeout 5 s) que notifica a todos los moderadores; sección "Alertas de emergencia" en `ModerationReportsScreen`.
- **HU-012:** desactivación lógica desde Ajustes (advertencia + contraseña actual + bloqueo si hay misiones `En progreso`) y por un moderador desde `ReportedUserDetailScreen` (sin contraseña, con motivo). Tabla `account_deactivations`, anonimización de `profiles`/`profile_private`, borrado de la foto, extensión compatible de `is_active_account()` y `get_my_account_status()` (`'Desactivada'`), `AccountStatus` en la app y salida a Welcome / aviso en Login.

### Out of Scope
- Notificaciones push (todo aviso va por `user_notifications` y la campana existente).
- Botón "Llamar al 123" en el pánico (posible mejora posterior).
- Reactivación de cuentas desactivadas.
- Perfil de moderador (HU-115): el cierre de sesión vive en la barra superior de las pantallas de moderación.
- Corregir deudas del equipo detectadas (tablas sin `active_account_required_*`, `applications` no versionado, `admin` vs `moderator`, avisos al denunciante en `suspend_reported_user`/"Desestimado"): se reportan, no se tocan.

## Capabilities

### New Capabilities
- `cierre-sesion-confirmado`: HU-123 + confirmación en Ajustes.
- `reportes-usuario`: HU-098 y HU-099.
- `seguimiento-reportes`: HU-103.
- `abandono-mision`: HU-074.
- `alerta-panico`: HU-073.
- `desactivacion-cuenta`: HU-012 (usuario y moderador).

### Modified Capabilities
- None (no hay specs en `openspec/specs/`).

## Approach

Capas vigentes (`domain` → `data` → `ui`): repositorios que lanzan, casos de uso con `Result<T>`, ViewModel + `StateFlow`, Koin, mensajes de negocio vía `Throwable.userMessage(fallback)`. Toda escritura sensible pasa por RPC `SECURITY DEFINER` con `SET search_path = ''`, `REVOKE ALL … FROM PUBLIC, anon, authenticated` y `GRANT EXECUTE` explícito. Un juego de scripts SQL por HU con la convención del equipo (`01_verificacion_previa` / `02_migracion` / `03_verificacion_posterior` / `04_rollback`) y espejo en `schema.sql`. TDD estricto, KDoc y textos en español.

**Orden de PR (un commit por HU, hecho a mano por David):** A HU-123 → B HU-098 → C HU-099 → D HU-103 → E HU-074 (con inspección previa de la BD) → F HU-073 → G HU-012 → Z cierre.

## Affected Areas

| Area | Impact | Description |
|------|--------|-------------|
| `domain/model` | New/Modified | `Report` (`ReportTarget`, `ReportReason`, `NewReport`), `MyReport`, `PublicReportStatus`, `PanicAlert`, `GeoPoint`, `AccountStatus` |
| `domain/repository` | New/Modified | `EmergencyRepository`, `LocationProvider` (nuevos); `ModerationRepository` (+`submitReport`, `getMyReports`, `deactivateReportedUser`), `ApplicationRepository` (+`abandonMission`), `AccountAccessRepository` (+`deactivateMyAccount`, estado tipado) |
| `domain/validation`, `domain/usecase` | New/Modified | `ReportValidator`; `SubmitReport`, `GetMyReports`, `AbandonMission`, `SendPanicAlert`, `GetPanicAlerts`, `DeactivateAccount`; `GetMyAccountStatusUseCase` compatible |
| `data/repository`, `data/location` | New/Modified | Implementaciones Supabase; `FusedLocationProvider` |
| `ui/components`, `ui/reports`, `ui/safety`, `ui/settings`, `ui/moderation` | New/Modified | `SignOutConfirmDialog`, `ReportSheet`, `MyReportsScreen`, `PanicButton`, `DeactivateAccountDialog`, VMs |
| `ui/missions/MissionDetailScreen`, `ui/missions/live/ProgressSignalSections` (`SolverLiveActions`), `LiveMissionPanelScreen`, `ui/applications/MyApplicationsScreen`, `ui/profile/publicprofile/PublicProfileSheet` | Modified | Puntos de entrada (avisar a Alex, Jojhan) |
| `AdminPanelScreen`, `ModerationReportsScreen`, `ReportedUserDetailScreen` | Modified | Cierre de sesión, alertas de pánico, desactivación por moderador (avisar a ssxm11) |
| `ui/auth/SessionViewModel`, `ui/navigation/AppNavigation`, `SettingsScreen` | Modified | Rama `Desactivada`, destinos `MyReports`, salida a Login, confirmaciones |
| `di/` | Modified | Registros nuevos |
| `supabase/changes/2026-12-XX_hu{098,103,074,073,012}_0{1..4}_*.sql`, `supabase/schema.sql` | New/Modified | RPC, índice, tablas, CHECK de `applications`, extensiones de `is_active_account`/`get_my_account_status`, política DELETE en `avatars` |

## Risks

| Risk | Likelihood | Mitigation |
|------|------------|------------|
| `applications` real difiere de `schema.sql` (trigger, grants por columna, CHECK) | High | Inspección de solo lectura (plan §5) antes de HU-074; sin grants ni columnas nuevas; `03_verificacion_posterior` comprueba que los grants que verifican hu048/hu067/hu068 no cambian |
| Cambiar `is_active_account()` afecta todas las políticas restrictivas | Med | Va al final (G); verificación posterior de no regresión con cuentas activa, suspendida y desactivada; rollback restaura la definición original |
| `GetMyAccountStatusUseCase` devuelve `Boolean` y trataría "Desactivada" como activa | Med | `AccountStatus` nuevo + contrato `Boolean` intacto; pruebas existentes sin cambios |
| SQL no aplicado en la BD compartida | High | PR A y C no requieren BD; scripts por HU entregados al tech lead con su verificación |
| Conflictos en archivos de compañeros (`SolverLiveActions`, `ModerationReportsScreen`, `MissionDetailScreen`) | Med | Cambios mínimos con parámetros opcionales; avisar antes de cada PR |
| Abandono altera el voto de rendición en curso | Low | Confirmar con Jojhan que `resolve_mission_surrender` cuenta solo `Aceptado` (inspección §5) |
| Sin permiso o señal de ubicación en una emergencia | Med | La alerta se envía igual sin coordenadas (D16) |

## Rollback Plan

Revertir commits en orden inverso (G→A); cada HU es un commit independiente. BD: cada HU trae `04_rollback.sql` que elimina sus RPC, tablas, índices y políticas. HU-074: reconstruye el CHECK original de `applications` (solo si no quedan filas `Abandonado`; el script las pasa antes a `Rechazado` o aborta con aviso). HU-012: restaura las definiciones previas de `is_active_account()` y `get_my_account_status()` y elimina la política DELETE del bucket; las anonimizaciones ya hechas **no** se revierten (dato destruido por diseño). HU-123 y HU-099 no tienen cambios de BD.

## Dependencies

- Tech lead aplica los scripts pendientes del Sprint 2 (perfil, bucket `avatars`) y despliega `login-telefono` antes de cualquier paso con BD.
- David ejecuta las consultas de inspección (plan §5) y comparte el resultado antes de escribir el SQL de HU-074.
- `play-services-location` para `FusedLocationProvider` (HU-073), agregada en `libs.versions.toml`.

## Success Criteria

- [ ] Escenarios Gherkin de HU-012, 073, 074, 098, 099, 103 y 123 verificados en dispositivo.
- [ ] `ktlintCheck detekt testDebugUnitTest assembleDebug` en verde en cada PR.
- [ ] Cada `03_verificacion_posterior.sql` pasa (grants, políticas restrictivas, no regresión de `applications` e `is_active_account`).
- [ ] `get_my_reports()` nunca expone prioridad, sanciones ni datos del denunciado.
