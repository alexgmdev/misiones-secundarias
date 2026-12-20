# Plan de implementación — Reportes, seguridad y cuenta (Sprint 3)

**Responsable:** David Chicaiza · **HU:** 012, 073, 074, 098, 099, 103, 123
**Base:** `dev/david-chicaiza` @ dec2f72 (merge de develop @ 30ad955, que trajo moderación con sanciones, suspensión de cuentas, notificaciones, señales en vivo, rendición y strikes)
**Estado:** v3, decisiones confirmadas por David el 2026-12-01 (D2, D7, D11, D12, D15 y D18).
**Commits:** los hace David manualmente, uno por HU. Se entregan el mensaje y la lista de archivos de cada HU.

---

## 1. Qué trajo develop y cómo afecta a cada HU

### 1.1 Piezas reutilizables, sin modificarlas

| Pieza (dueño probable) | Qué es | Uso en este sprint |
|---|---|---|
| `moderation_reports` + `ModerationReport`, `ReportStatus`, `ModerationReportsScreen` (ssxm11) | Cola de moderación con filtros, detalle de misión o usuario denunciado, "Marcar en revisión", suspender | **HU-098/099** insertan en esa misma tabla. Los moderadores verán los reportes nuevos sin cambiar nada. `target_id` debe ser el **UUID** de la misión o del usuario, porque `ReportedMissionDetail` y `ReportedUserDetail` lo leen así |
| `mark_moderation_report_in_review()` | Pasa el reporte a "En revisión" y **ya notifica al denunciante** en `user_notifications` | **HU-103:** el denunciante ya recibe aviso en la campana. Nosotros agregamos la lista "Mis reportes" |
| `user_notifications` + campana en `MainMenuScreen` + `NotificationsScreen` | Notificaciones dentro de la app. Solo se insertan desde funciones `SECURITY DEFINER` (el cliente no tiene INSERT). Columnas: `title`, `message`, `source_report_id?`, sin campo de tipo | **HU-074** (avisar al publicador) y **HU-073** (avisar a moderadores) insertan filas desde sus RPC. Sin push: se resuelve la "notificación" sin dependencias nuevas |
| `is_active_account()` + políticas RESTRICTIVE `active_account_required_*` | Corta el acceso a los datos de cuentas suspendidas en casi todas las tablas, aunque el token siga vigente | **HU-012:** si la desactivación también hace que `is_active_account()` devuelva `false`, el acceso queda bloqueado de inmediato **sin** Edge Function ni baneo en Auth |
| `get_my_account_status()` + `SessionViewModel.checkAccountAccess` / `refreshAccountAccess` (ON_RESUME) | Revisa el estado de la cuenta después del login, en el arranque y al volver a la app | **HU-012** se engancha aquí para expulsar una cuenta desactivada |
| `SolverLiveActions(application)` en `ui/missions/live/ProgressSignalSections.kt` (Jojhan) | Acciones del solucionador durante la misión (ánimo, señales, voto de rendición). Se muestra en `MyApplicationsScreen` cuando `Aceptado` + `En progreso` | Es **la vista en vivo del solucionador**. Aquí van los botones "Abandonar misión" (HU-074) y Pánico (HU-073) |
| `LiveMissionPanelScreen` (Alex/Jojhan) | Panel del publicador. Los participantes salen de `GetLivePanelParticipantsUseCase`, que **filtra `Aceptado`** | **HU-074:** basta con cambiar el estado de la postulación para que el avatar desaparezca. **HU-073:** botón de pánico del publicador |
| `ui/UserMessage.kt` (`Throwable.userMessage(fallback)`) | Muestra el mensaje solo si es `IllegalStateException` y no contiene datos técnicos | Se usa en todos los ViewModels nuevos (reglas de negocio con `check` o `error`) |
| `SignOutUseCase` | Cierre de sesión | **HU-012** y **HU-123** |

### 1.2 Lo que develop **no** cubre (sigue siendo trabajo nuestro)

- **Ningún flujo para que un usuario cree un reporte**, ni consulta de "mis reportes". No existe política de SELECT propio en `moderation_reports`.
- **Rendición (HU-063) ≠ abandonar.** Es un voto grupal del equipo (70 %) que cancela toda la misión. No hay forma de que **un** solucionador se retire de una misión en curso, y `cancelApplication` lo rechaza explícitamente.
- **`ParticipantAlert` ≠ pánico.** Es un aviso local al publicador, derivado del ánimo y las señales: sin tabla, sin ubicación y sin moderadores. HU-073 queda libre.
- **No hay cierre de sesión** en `AdminPanelScreen` ni en las pantallas de moderación, ni perfil de moderador (HU-115).
- **No hay estado "desactivada".** `account_suspensions` no sirve: el usuario quedaría en la pantalla de apelación.

### 1.3 Riesgos detectados en lo que llegó

1. **`applications` en la BD real no coincide con `schema.sql`.** Existen `arrived_at` e `is_on_way`, un trigger `enforce_application_client_write()` y grants por columna (UPDATE solo en `status, is_on_way, arrived_at`), pero nada de eso está versionado. Las verificaciones previas de hu048, hu067 y hu068 **comprueban esos grants exactos**. Por eso HU-074 **no agrega grants ni columnas a `applications`**: todo pasa por un RPC, y el estado nuevo exige rehacer el CHECK con la lista completa (`…, 'Cancelada por moderación'`). Antes hay que inspeccionar la BD (§5).
2. **`is_active_account()` se evalúa en cada política restrictiva.** Modificarla para HU-012 afecta toda la app: se hace con una prueba de no regresión (las cuentas activas y las suspendidas se comportan igual que antes).
3. **`GetMyAccountStatusUseCase` devuelve `Boolean`** (`true` solo si es "Suspendida"). Un tercer valor "Desactivada" se trataría como cuenta activa. Hay que extenderlo sin romper sus pruebas (D11).
4. **Tablas nuevas sin `active_account_required_*`:** `user_appeals`, `mission_moods`, `mission_progress_signals`, `surrender_*` y las de hu067–072. Una cuenta suspendida o desactivada sigue escribiendo en ellas. Lo reportamos al equipo; nuestras tablas nuevas **sí** tendrán la política.
5. **`suspend_reported_user` no notifica al denunciante, y no hay función para "Desestimado"**. HU-103 mostrará esos cambios en "Mis reportes", pero no llegará aviso a la campana. Se sugiere al equipo de moderación.
6. **`admin` vs `moderator`:** la BD solo acepta `moderator`, pero la app también acepta `admin`. No se toca en este sprint.

---

## 2. Decisiones de diseño (v2)

| # | Decisión | Propuesta |
|---|---|---|
| D1 | Convención SQL | La del equipo: `supabase/changes/2026-12-XX_huNNN_01_verificacion_previa.sql / 02_migracion.sql / 03_verificacion_posterior.sql / 04_rollback.sql`, con `BEGIN; SET LOCAL lock_timeout='5s'`, preflight, `SET search_path = ''`, `REVOKE ALL … FROM PUBLIC, anon, authenticated` + `GRANT` explícito y verificación de permisos al final. **Un juego de scripts por HU**, que viaja en el commit de esa HU. Se actualiza también `schema.sql` |
| D2 ✅ | Motivos de reporte | Catálogo fijo en la app (`ReportReason`) guardado como texto en `reason`. **Misión:** Información falsa · Estafa o fraude · Actividad peligrosa · Contenido inapropiado · Otro. **Usuario:** Conducta irrespetuosa · Acoso · Suplantación · Comportamiento peligroso · Otro |
| D3 | Reportes vacíos | El motivo es obligatorio. La descripción es obligatoria (10–500 caracteres) si el motivo es "Otro". Se valida en `ReportValidator` y otra vez en el RPC |
| D4 | Crear reporte | RPC `submit_moderation_report(p_target_type, p_target_id, p_reason, p_details)` `SECURITY DEFINER`. Valida que el destino exista, que no sea uno mismo ni la misión propia y que no haya duplicado abierto (índice único parcial con `status IN ('Pendiente','En revisión')`). Asigna prioridad: `Alta` para motivos de peligro o acoso y `Media` para el resto. **No se revoca** el INSERT existente, para no afectar a nadie |
| D5 | Puntos de entrada | "Reportar misión" en `MissionDetailScreen` (menú ⋮ de la barra superior, oculto si eres el publicador). "Reportar usuario" en `PublicProfileSheet` (propio, oculto en tu perfil). Una sola hoja compartida, `ReportSheet` |
| D6 | Mis reportes (HU-103) | RPC `get_my_reports()` `SECURITY DEFINER` que devuelve solo `id, target_type, target_label, reason, public_status, created_at`. Nunca devuelve `priority`, sanciones ni datos del denunciado. Se entra desde una tarjeta "Mis reportes" en Ajustes → Seguridad (evita tocar `MainMenuScreen`, que tiene mucho tráfico) |
| D7 ✅ | Estados visibles | Pendiente → **Recibido** · En revisión → **En revisión por moderación** · Resuelto y Desestimado → **Resuelto** |
| D8 | Abandonar (HU-074) | Estado nuevo `Abandonado` en `applications.status` (rehaciendo el CHECK con todos los valores actuales) y tabla `mission_abandonments(application_id PK, mission_id, solver_id, abandoned_at)` para la hora, sin columnas nuevas en `applications`. RPC `abandon_mission(p_application_id)` `SECURITY DEFINER`: valida que la postulación sea propia, `Aceptado` y la misión `En progreso`; cambia el estado, registra e **inserta una notificación al publicador**: "{apodo} abandonó la misión «{título}»" |
| D9 | Efectos del abandono | El avatar desaparece del panel porque el filtro `Aceptado` ya existe. El solucionador pierde de inmediato los permisos de ánimo, señales y voto, porque esas políticas exigen `Aceptado`. El voto de rendición abierto recalcula su base con menos participantes (confirmar con Jojhan que el trigger cuenta solo `Aceptado`) |
| D10 | UI del abandono | Botón "Abandonar misión" (`AlertCoral`) en `SolverLiveActions`, con un diálogo de advertencia. Al confirmar, vuelve al menú principal (callback `onLeftMission`) |
| D11 ✅ | Desactivación (HU-012) | **Sin Edge Function.** Tabla `account_deactivations(user_id PK, deactivated_at)`. RPC `deactivate_my_account()` `SECURITY DEFINER`: inserta la fila, anonimiza `profiles` (`full_name='Usuario eliminado'`, borra nickname, description, avatar y foto) y borra el teléfono de `profile_private`. **Extensiones mínimas** al código del equipo: `is_active_account()` también exige que no exista desactivación, y `get_my_account_status()` devuelve `'Desactivada'`. En la app, un `AccountStatus` (Activa/Suspendida/Desactivada), y `GetMyAccountStatusUseCase` mantiene su contrato `Boolean` para no romper a quien lo usa |
| D12 ✅ | Confirmación de desactivación | **Desde Ajustes (el propio usuario):** diálogo de advertencia + **contraseña actual** (reutiliza la reautenticación de HU-010) + bloqueo si tiene misiones propias o participaciones `En progreso`. **Por un moderador tras la revisión de un reporte:** sin contraseña, solo un diálogo de confirmación con motivo, desde `ReportedUserDetailScreen`. La lógica SQL es común (`deactivate_account_internal(p_user_id)`, sin grant a clientes) y la exponen dos RPC: `deactivate_my_account()` y `moderator_deactivate_account(p_report_id, p_reason)`. Esta última valida el rol `moderator`, deja el reporte en `Resuelto` y registra la sanción en `moderation_sanctions` (`sanction_type = 'Desactivación de cuenta'`) |
| D13 | Después de desactivar | La app llama `signOut`, va a `Welcome` y muestra "Tu cuenta fue desactivada". Si alguien inicia sesión después con esa cuenta, `checkAccountAccess` detecta `Desactivada`, cierra sesión y muestra "Esta cuenta está desactivada" en el login. Nunca lleva a la apelación, que queda solo para suspendidas |
| D14 | Foto al desactivar | Política nueva de DELETE en la carpeta propia del bucket `avatars`. La app borra `{uid}/foto.jpg` antes de llamar al RPC; si falla, continúa (la URL ya queda desvinculada) |
| D15 ✅ | Pánico (HU-073) | Tabla `mission_panic_alerts(id, mission_id, user_id, lat, lon, accuracy_m, status 'Abierta'|'Atendida', created_at)`. RPC `send_panic_alert(...)` `SECURITY DEFINER` que valida que el usuario participe (`Aceptado` o publicador) y que la misión esté `En progreso`, y **notifica a todos los moderadores** por `user_notifications`. Sección destacada "Alertas de emergencia" en `ModerationReportsScreen`. **Sin "Llamar al 123" por ahora** (se puede agregar después) |
| D16 | Ubicación del pánico | Interfaz `LocationProvider` en el dominio, con implementación Fused y timeout de 5 s. Sin permiso o sin señal, la alerta **se envía igual** sin coordenadas. No se refactoriza `MissionDetailScreen`; el código del equipo puede migrar después |
| D17 | Dónde se ve el pánico | Botón flotante en `SolverLiveActions` (solucionador) y en `LiveMissionPanelScreen` (publicador), solo con la misión `En progreso`. Confirmación de un toque |
| D18 ✅ | Cierre de sesión de moderador (HU-123) | Ícono "Cerrar sesión" en la `TopAppBar` de `AdminPanelScreen` y `ModerationReportsScreen`, con un `SignOutConfirmDialog` compartido. Va a **Login**. **La misma confirmación se aplica al botón "Cerrar sesión" de Ajustes**, que conserva su destino actual (Welcome con aviso) |

---

## 3. Archivos por HU

| HU | Nuevos | Modificados (dueño a avisar) |
|---|---|---|
| 123 | `ui/components/SignOutConfirmDialog.kt`, `ui/moderation/ModeratorSignOutViewModel.kt` + pruebas | `AdminPanelScreen`, `ModerationReportsScreen` (ssxm11); `AppNavigation` (salida a Login); `SettingsScreen` (confirmación) |
| 098 | SQL hu098 01–04; `domain/model/Report.kt` (`ReportTarget`, `ReportReason`, `NewReport`); `ReportValidator`; `SubmitReportUseCase`; `ui/reports/ReportSheet.kt` + `ReportViewModel.kt` | `ModerationRepository(+Impl)`: `+submitReport` (actualizar los fakes de prueba existentes); `MissionDetailScreen` (Alex, menú ⋮); `di/` |
| 099 | — (reutiliza `ReportSheet`) | `PublicProfileSheet` (propio) |
| 103 | SQL hu103 01–04; `MyReport`, `PublicReportStatus`; `GetMyReportsUseCase`; `ui/reports/MyReportsScreen.kt` + VM | `ModerationRepository(+Impl)` `+getMyReports`; `SettingsScreen` (tarjeta); `AppNavigation` (`MyReports`) |
| 074 | SQL hu074 01–04; `AbandonMissionUseCase` | `ApplicationRepository(+Impl)` `+abandonMission`; `SolverLiveActions` / `MyApplicationsScreen` (Jojhan); `AppNavigation` |
| 073 | SQL hu073 01–04; `PanicAlert`, `GeoPoint`; `LocationProvider` + `FusedLocationProvider`; `EmergencyRepository(+Impl)`; `SendPanicAlertUseCase`, `GetPanicAlertsUseCase`; `ui/safety/PanicButton.kt` + VM | `SolverLiveActions` (Jojhan), `LiveMissionPanelScreen` (Alex/Jojhan), `ModerationReportsScreen` (ssxm11); `di/` |
| 012 | SQL hu012 01–04 (tabla, RPC, extensión de `is_active_account` y `get_my_account_status`, DELETE en el bucket); `AccountStatus`; `DeactivateAccountUseCase`; `ui/settings/DeactivateAccountDialog.kt` + VM | `AccountAccessRepository(+Impl)` (ssxm11); `GetMyAccountStatusUseCase` (compatible); `SessionViewModel` y `AppNavigation` (rama "Desactivada"); `SettingsScreen`; `ModerationRepository(+Impl)` `+deactivateReportedUser`, `ReportedUserDetailScreen` (ssxm11, acción del moderador) |

---

## 4. Orden de trabajo (un commit por HU)

| Paso | HU | Por qué en este orden | Requiere en Supabase |
|---|---|---|---|
| A | **123** | Pequeña, sin BD; avance inmediato | — |
| B | **098** | Abre la cadena de reportes; los moderadores ya tienen la cola | hu098 (RPC + índice) |
| C | **099** | Reutiliza todo lo de B | — |
| D | **103** | Depende de que existan reportes | hu103 (RPC) |
| E | **074** | Toca `applications`: requiere inspeccionar la BD real antes | Inspección + hu074 |
| F | **073** | Comparte vista con E (`SolverLiveActions`) | hu073 |
| G | **012** | Toca `is_active_account()` (global): va al final, con pruebas de no regresión | hu012 |
| Z | Cierre | Matriz de pruebas, `/sdd-verify`, `/sdd-archive`, pruebas en dispositivo | — |

**Antes de cualquier paso con BD:** aplicar los scripts pendientes del Sprint 2 (perfil y bucket `avatars`) y desplegar `login-telefono`, si aún no se ha hecho.

---

## 5. Inspección previa de la BD (antes de HU-074)

Ejecutar en el SQL Editor de Supabase (solo lectura) y compartir el resultado:

```sql
-- Nombre y definición del CHECK de estado
SELECT conname, pg_get_constraintdef(oid) FROM pg_constraint
WHERE conrelid = 'public.applications'::regclass AND contype = 'c';
-- Trigger no versionado
SELECT pg_get_functiondef('public.enforce_application_client_write'::regproc);
-- Grants por columna
SELECT grantee, privilege_type, column_name FROM information_schema.column_privileges
WHERE table_schema='public' AND table_name='applications' AND grantee='authenticated';
-- ¿El voto de rendición cuenta solo 'Aceptado'?
SELECT pg_get_functiondef('public.resolve_mission_surrender'::regproc);
```

---

## 6. Pruebas (TDD estricto, RED → GREEN)

- **Reportes:** motivo vacío; "Otro" sin descripción; reportarse a sí mismo o la misión propia; duplicado → "Ya tienes un reporte abierto sobre esto"; mapeo de estados (Desestimado → Resuelto); lista vacía.
- **Abandono:** fuera de `En progreso` → error; éxito → evento `LeftMission`; cancelar el diálogo no llama al caso de uso.
- **Pánico:** sin ubicación se envía igual; timeout de ubicación; error de red → reintento visible.
- **Desactivación:** contraseña incorrecta; misiones activas; éxito → `signOut`. `SessionViewModel` con estado `Desactivada` → Welcome con aviso, nunca `AccountAppeal`. **No regresión:** `Suspendida` sigue yendo a la apelación y `Activa` al menú.
- **HU-123:** confirmar → `signOut` y navegación a Login; cancelar → nada.
- **SQL:** cada `03_verificacion_posterior` comprueba los grants, las políticas restrictivas y que los grants de `applications` que verifican hu048, hu067 y hu068 no cambien.

---

## 7. Coordinación con el equipo

| Con | Tema |
|---|---|
| ssxm11 (moderación y cuentas) | Botón de cerrar sesión en sus pantallas (HU-123); sección de alertas de pánico; cambio compatible en `get_my_account_status`, `is_active_account` y `AccountAccessRepository`; sugerir notificar al denunciante en `suspend_reported_user` y en "Desestimado" |
| Jojhan (señales en vivo y rendición) | Botones de Abandonar y Pánico en `SolverLiveActions`; efecto del abandono en el voto de rendición |
| Alex (panel en vivo, ficha y strikes) | Menú ⋮ en `MissionDetailScreen`; pánico en `LiveMissionPanelScreen`; confirmar si un participante que abandona puede recibir strike (hu068) |
| Todos | Tablas nuevas sin `active_account_required_*`; `applications` no versionado en `schema.sql`; `admin` vs `moderator` |
