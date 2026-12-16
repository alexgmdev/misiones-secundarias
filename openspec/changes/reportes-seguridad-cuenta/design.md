# Design: Reportes, seguridad y cuenta (HU-012, HU-073, HU-074, HU-098, HU-099, HU-103, HU-123)

> Supera las 800 palabras: 7 HU, cinco juegos de scripts SQL, extensiones a funciones globales del equipo y cinco diagramas de secuencia (regla `design` de `openspec/config.yaml`). Base: `dev/david-chicaiza` @ `dec2f72` (develop @ `30ad955`). Fuente de decisiones: `plan.md` v3 (D2, D7, D11, D12, D15 y D18 confirmadas por David el 2026-12-01).

## Technical Approach

Mismo patrón que `perfil-configuracion`: `domain/{model,repository,validation,usecase}` → `data/repository` → `ui/<feature>`. Los repositorios **lanzan**; los casos de uso devuelven `Result<T>`; los ViewModels exponen `StateFlow<XUiState>` + `SharedFlow` de eventos de una sola vez y traducen errores con `Throwable.userMessage(fallback)` (`ui/UserMessage.kt`): las reglas de negocio llegan como `IllegalStateException` con el texto en español (validaciones locales con `check`/`error`, y los `RAISE EXCEPTION` del RPC traducidos en el `*RepositoryImpl`). Toda escritura sensible pasa por RPC `SECURITY DEFINER`; no se agregan grants de tabla a clientes. Se reutilizan sin modificarlas `moderation_reports`, `user_notifications` + campana, `mark_moderation_report_in_review()`, `SignOutUseCase`, el filtro `Aceptado` de `GetLivePanelParticipantsUseCase` y la reautenticación de HU-010. Las únicas extensiones al código del equipo son compatibles: `is_active_account()`, `get_my_account_status()`, `AccountAccessRepository`, y parámetros opcionales en pantallas de compañeros. Specs: `specs/{cierre-sesion-confirmado,reportes-usuario,seguimiento-reportes,abandono-mision,alerta-panico,desactivacion-cuenta}/spec.md`.

## Architecture Decisions

| # | Decisión | Rechazado | Rationale |
|---|----------|-----------|-----------|
| D1 | Convención SQL del equipo: `supabase/changes/2026-12-XX_huNNN_{01_verificacion_previa,02_migracion,03_verificacion_posterior,04_rollback}.sql`; `02` con `BEGIN; SET LOCAL lock_timeout = '5s'`, bloque `DO $preflight$`, funciones con `SET search_path = ''`, `REVOKE ALL … FROM PUBLIC, anon, authenticated` + `GRANT` explícito, `notify pgrst, 'reload schema'`, `COMMIT`; `01` y `03` en `BEGIN TRANSACTION READ ONLY`. Un juego por HU con BD (098, 103, 074, 073, 012), en el commit de esa HU, con espejo en `schema.sql` | Un archivo único por change; migraciones CLI | Es la convención vigente (hu067–hu072); un juego por HU permite aplicar y revertir cada HU por separado |
| D2 ✅ | Catálogo fijo `ReportReason` (enum con `label`, `target`, `isHighPriority`) guardado como texto en `reason`. Misión: Información falsa · Estafa o fraude · Actividad peligrosa · Contenido inapropiado · Otro. Usuario: Conducta irrespetuosa · Acoso · Suplantación · Comportamiento peligroso · Otro | Tabla de motivos en BD; texto libre | Sin migración para el catálogo; la cola de moderación ya muestra `reason` como texto |
| D3 | Motivo obligatorio; descripción 10–500 (trim) si "Otro", ≤ 500 siempre. `ReportValidator` puro en la app y la misma regla en el RPC | Validar solo en la app | "No se pueden realizar reportes vacíos" aplica también a llamadas directas a la API |
| D4 | RPC `submit_moderation_report(p_target_type, p_target_id, p_reason, p_details)` `SECURITY DEFINER`: valida destino existente, no autorreporte, no misión propia, sin duplicado abierto (índice único parcial `moderation_reports_open_unique (reporter_id, target_type, target_id) WHERE status IN ('Pendiente','En revisión')`, `23505` → mensaje); prioridad `Alta` para Actividad peligrosa / Comportamiento peligroso / Acoso, `Media` el resto. **No** se revoca el INSERT existente | Insertar con postgrest directo; revocar INSERT | El cliente no puede fijar prioridad ni saltarse reglas; revocar el INSERT podría romper flujos de compañeros |
| D5 | "Reportar misión" en el menú ⋮ de la `TopAppBar` de `MissionDetailScreen` (oculto si eres el publicador); "Reportar usuario" en `PublicProfileSheet` (oculto en tu perfil). Una sola `ReportSheet(target: ReportTarget)` con su `ReportViewModel` | Pantallas separadas por tipo | Un componente, una prueba; cambios mínimos en archivos de Alex |
| D6 | HU-103 por RPC `get_my_reports()` `SECURITY DEFINER` que devuelve `id, target_type, target_label, reason, public_status, created_at` del propio usuario; entrada en Ajustes → Seguridad ("Mis reportes") | Política SELECT propia en `moderation_reports`; tarjeta en `MainMenuScreen` | El RPC fija las columnas expuestas (nunca `priority` ni sanciones) y resuelve `target_label` con permisos de definidor; `MainMenuScreen` tiene mucho tráfico |
| D7 ✅ | `PublicReportStatus`: Pendiente → "Recibido"; En revisión → "En revisión por moderación"; Resuelto y Desestimado → "Resuelto". El mapeo vive en el RPC (`public_status`) y en `PublicReportStatus.fromDb` (defensa) | Mostrar el estado interno | No revela si el reporte fue desestimado ni la sanción |
| D8 | HU-074: estado `Abandonado` en `applications.status` (CHECK reconstruido con la lista completa observada en la BD real, que incluye `'Cancelada por moderación'`) + tabla `mission_abandonments(application_id PK, mission_id, solver_id, abandoned_at)`. RPC `abandon_mission(p_application_id)` valida propiedad, `Aceptado` y misión `En progreso`; cambia el estado, registra la hora y notifica al publicador | Columna `abandoned_at` en `applications`; reutilizar `Rechazado`; `cancelApplication` | `applications` real tiene grants por columna y un trigger no versionado que hu048/hu067/hu068 verifican: no se tocan columnas ni grants. `Abandonado` distingue la baja voluntaria del rechazo |
| D9 | Efectos del abandono sin código adicional: el panel filtra `Aceptado`, y las políticas de ánimo, señales y voto exigen `Aceptado`. El voto de rendición abierto recalcula la base si `resolve_mission_surrender` cuenta solo `Aceptado` (verificar en la inspección §5 con Jojhan) | Recalcular desde la app | Reutiliza invariantes existentes |
| D10 | Botón "Abandonar misión" (`AlertCoral`) en `SolverLiveActions` con diálogo; evento `AbandonEvent.LeftMission` → callback `onLeftMission` → `MainMenu` con aviso | Navegar desde el VM | Navegación manual centralizada en `AppNavigation` |
| D11 ✅ | HU-012 sin Edge Function: tabla `account_deactivations(user_id PK, deactivated_at, deactivated_by, source_report_id?)`; `is_active_account()` exige además `NOT EXISTS (… account_deactivations …)`; `get_my_account_status()` devuelve `'Desactivada'` (prioridad sobre `'Suspendida'`). App: `enum class AccountStatus { ACTIVA, SUSPENDIDA, DESACTIVADA }`, `AccountAccessRepository.getMyAccountStatus()` sigue devolviendo `String` y se agrega `GetAccountStatusUseCase` tipado; `GetMyAccountStatusUseCase` conserva `Boolean` (`true` solo `SUSPENDIDA`) | Edge Function con `auth.admin.deleteUser`/ban; reutilizar `account_suspensions` | Las políticas `active_account_required_*` ya cortan el acceso con el token vigente; `account_suspensions` llevaría a la apelación |
| D12 ✅ | Dos caminos, una lógica: `deactivate_account_internal(p_user_id, p_actor, p_report_id)` (sin grant a clientes) expuesta por `deactivate_my_account()` (bloquea si hay misiones/participaciones `En progreso`; la contraseña se valida antes en la app con la reautenticación de HU-010) y `moderator_deactivate_account(p_report_id, p_reason)` (rol `moderator` + `is_active_account()`, reporte de tipo `Usuario`, deja el reporte `Resuelto`, inserta `moderation_sanctions` con `sanction_type = 'Desactivación de cuenta'` y `moderation_audit_log`), sin contraseña, desde `ReportedUserDetailScreen` | Un solo RPC con parámetro de modo; pedir contraseña al moderador | Un moderador no conoce la contraseña ajena; la lógica común evita divergencias en la anonimización |
| D13 | Tras desactivar: `signOut` → `Welcome` con "Tu cuenta fue desactivada". `SessionViewModel.checkAccountAccess`/`refreshAccountAccess` con `DESACTIVADA` → `signOut` + `Login` con "Esta cuenta está desactivada"; nunca `AccountAppeal` | Pantalla dedicada | La apelación es solo para suspendidas |
| D14 | Política nueva `avatars_delete_own` (DELETE en `storage.objects` con `bucket_id = 'avatars'` y carpeta `auth.uid()`); la app borra `{uid}/foto.jpg` antes del RPC y continúa si falla. El camino del moderador no borra el archivo (solo desvincula `photo_url`) | Borrar desde SQL (`storage.objects`) | La API de Storage no se debe saltar desde SQL; la URL desvinculada deja de mostrarse |
| D15 ✅ | HU-073: tabla `mission_panic_alerts(id, mission_id, user_id, lat, lon, accuracy_m, status 'Abierta'\|'Atendida', created_at)`; RPC `send_panic_alert(p_mission_id, p_lat, p_lon, p_accuracy_m)` valida participación (`Aceptado` o publicador) y misión `En progreso`, inserta y notifica a **todos** los `moderator` en `user_notifications`; RPC `get_open_panic_alerts()` para moderadores; sección "Alertas de emergencia" en `ModerationReportsScreen`. Sin "Llamar al 123" | Push/FCM; reutilizar `ParticipantAlert` | Sin dependencias nuevas de infraestructura; `ParticipantAlert` es local al publicador |
| D16 | `interface LocationProvider { suspend fun currentLocation(): GeoPoint? }` en dominio; `FusedLocationProvider` (data) con `withTimeoutOrNull(5_000)` y `null` si no hay permiso/señal. La alerta se envía igual sin coordenadas. No se refactoriza la ubicación de `MissionDetailScreen` | Pedir permiso antes de enviar; bloquear hasta tener ubicación | En una emergencia el envío no puede depender de la ubicación |
| D17 | `PanicButton` (FAB coral) + `PanicViewModel(missionId)` en `SolverLiveActions` y `LiveMissionPanelScreen`, solo con misión `En progreso`; confirmación de un toque; error con "Reintentar" que reenvía sin reconfirmar | Botón global en toda la app | El backlog pide visibilidad "durante todo el evento"; limitarlo a `En progreso` coincide con la regla del RPC |
| D18 ✅ | HU-123: ícono "Cerrar sesión" en la `TopAppBar` de `AdminPanelScreen` y `ModerationReportsScreen`, `SignOutConfirmDialog` sin estado y compartido (`ui/components`), `ModeratorSignOutViewModel` (evento `SignedOut`) → `Login`. Ajustes usa el mismo diálogo y conserva su destino (Welcome + "Sesión cerrada correctamente") | Perfil de moderador (HU-115) | HU-115 no está en el sprint; la barra superior es el único lugar común |

## Data Flow

### Envío de reporte (HU-098 / HU-099)

```mermaid
sequenceDiagram
    actor U as Usuario
    participant S as ReportSheet
    participant VM as ReportViewModel
    participant UC as SubmitReportUseCase
    participant V as ReportValidator
    participant R as ModerationRepositoryImpl
    participant DB as Supabase (RPC submit_moderation_report)
    U->>S: elige motivo, escribe descripción, "Enviar reporte"
    S->>VM: submit()
    VM->>UC: invoke(NewReport(target, reason, details))
    UC->>V: validate(reason, details)
    alt inválido
        V-->>UC: ReportFieldError
        UC-->>VM: Result.failure(IllegalStateException("Selecciona un motivo"…))
        VM-->>S: error por campo (sin backend)
    else válido
        UC->>R: submitReport(newReport)
        R->>DB: rpc(p_target_type, p_target_id, p_reason, p_details)
        DB->>DB: existe destino? no autorreporte? no misión propia?
        DB->>DB: INSERT moderation_reports (Pendiente, prioridad por motivo)
        alt índice único parcial (23505) / RAISE
            DB-->>R: error
            R-->>UC: throw IllegalStateException("Ya tienes un reporte abierto sobre esto")
            UC-->>VM: Result.failure
            VM-->>S: mensaje, conserva lo escrito
        else ok
            DB-->>R: report_id
            R-->>UC: Unit
            UC-->>VM: Result.success
            VM-->>S: evento Sent → cierra hoja + "Reporte enviado. Moderación lo revisará pronto."
        end
    end
```

### Abandono de misión (HU-074)

```mermaid
sequenceDiagram
    actor So as Solucionador
    participant SLA as SolverLiveActions
    participant VM as AbandonMissionViewModel
    participant UC as AbandonMissionUseCase
    participant R as ApplicationRepositoryImpl
    participant DB as RPC abandon_mission
    participant N as user_notifications
    participant P as LiveMissionPanelScreen (publicador)
    So->>SLA: "Abandonar misión"
    SLA->>So: diálogo "¿Abandonar la misión?"
    So->>SLA: "Abandonar"
    SLA->>VM: confirm(applicationId)
    VM->>UC: invoke(applicationId)
    UC->>R: abandonMission(applicationId)
    R->>DB: rpc(p_application_id)
    DB->>DB: FOR UPDATE: propia, 'Aceptado', misión 'En progreso'
    DB->>DB: UPDATE applications SET status='Abandonado'
    DB->>DB: INSERT mission_abandonments
    DB->>N: INSERT (publisher_id, "Un participante abandonó la misión", "{apodo} abandonó la misión «{título}»")
    DB-->>R: ok
    UC-->>VM: Result.success
    VM-->>SLA: evento LeftMission
    SLA->>So: onLeftMission → MainMenu + "Abandonaste la misión"
    P->>P: próxima recarga: GetLivePanelParticipants filtra 'Aceptado' → avatar desaparece
```

### Alerta de pánico (HU-073)

```mermaid
sequenceDiagram
    actor Pa as Participante
    participant B as PanicButton
    participant VM as PanicViewModel
    participant UC as SendPanicAlertUseCase
    participant L as LocationProvider (Fused)
    participant R as EmergencyRepositoryImpl
    participant DB as RPC send_panic_alert
    participant N as user_notifications (moderadores)
    Pa->>B: "Pánico"
    B->>Pa: "¿Enviar alerta de emergencia?"
    Pa->>B: "Enviar alerta"
    B->>VM: send()
    VM->>UC: invoke(missionId)
    UC->>L: currentLocation()
    alt permiso + señal < 5 s
        L-->>UC: GeoPoint(lat, lon, accuracy)
    else sin permiso / timeout
        L-->>UC: null
    end
    UC->>R: sendPanicAlert(missionId, geoPoint?)
    R->>DB: rpc(p_mission_id, p_lat, p_lon, p_accuracy_m)
    DB->>DB: is_active_account(), participante, 'En progreso'
    DB->>DB: INSERT mission_panic_alerts (Abierta)
    DB->>N: INSERT por cada profile con role='moderator'
    DB-->>R: alert_id
    UC-->>VM: Result.success
    VM-->>B: "Alerta enviada. Moderación fue notificada."
    Note over VM,B: en fallo: "No se pudo enviar la alerta" + "Reintentar" (reenvía sin reconfirmar)
```

### Desactivación propia (HU-012)

```mermaid
sequenceDiagram
    actor U as Usuario
    participant D as DeactivateAccountDialog
    participant VM as DeactivateAccountViewModel
    participant UC as DeactivateAccountUseCase
    participant A as AuthRepository
    participant ST as Storage avatars
    participant AR as AccountAccessRepositoryImpl
    participant DB as RPC deactivate_my_account
    participant Nav as AppNavigation
    U->>D: "Eliminar / Desactivar cuenta" → contraseña → "Desactivar cuenta"
    D->>VM: confirm(password)
    VM->>UC: invoke(password)
    UC->>UC: password vacía? → "Este campo es obligatorio"
    UC->>A: signIn(currentUserEmail(), password)
    alt InvalidCredentials
        A-->>UC: error → "La contraseña actual es incorrecta"
    else ok
        UC->>ST: delete("{uid}/foto.jpg") (fallo ignorado)
        UC->>AR: deactivateMyAccount()
        AR->>DB: rpc()
        DB->>DB: ¿misiones o participaciones 'En progreso'? → RAISE
        DB->>DB: deactivate_account_internal(uid): INSERT account_deactivations, anonimiza profiles, borra teléfono
        DB-->>AR: ok
        UC->>A: signOut()
        UC-->>VM: Result.success
        VM-->>Nav: evento Deactivated → Welcome + "Tu cuenta fue desactivada"
    end
```

### Desactivación por moderador y detección posterior (HU-012)

```mermaid
sequenceDiagram
    actor M as Moderador
    participant RUD as ReportedUserDetailScreen
    participant MR as ModerationRepositoryImpl
    participant DB as RPC moderator_deactivate_account
    participant X as App de UserX
    participant SVM as SessionViewModel
    M->>RUD: "Desactivar cuenta" + motivo → confirmar
    RUD->>MR: deactivateReportedUser(reportId, reason)
    MR->>DB: rpc(p_report_id, p_reason)
    DB->>DB: role='moderator' AND is_active_account(); reporte tipo 'Usuario'
    DB->>DB: deactivate_account_internal(target)
    DB->>DB: UPDATE moderation_reports SET status='Resuelto'
    DB->>DB: INSERT moderation_sanctions ('Desactivación de cuenta') + moderation_audit_log
    DB-->>MR: ok → "Cuenta desactivada"
    Note over X: token vigente, pero active_account_required_* ya rechaza el acceso
    X->>SVM: ON_RESUME → refreshAccountAccess()
    SVM->>SVM: GetAccountStatusUseCase → DESACTIVADA
    SVM->>X: signOut → Login + "Esta cuenta está desactivada" (nunca AccountAppeal)
```

## SQL por HU

Todos los scripts en `supabase/changes/`; fecha real al crearlos (`2026-12-XX`). Cada `03_verificacion_posterior` comprueba: existencia y firma de funciones, `prosecdef = true`, `proconfig` con `search_path=""`, `has_function_privilege` (anon = false, authenticated = true; internas = false para ambos), RLS activa y política `active_account_required_<tabla>` en cada tabla nueva, y que los grants por columna de `applications` (`status, is_on_way, arrived_at`) sigan exactamente iguales.

| HU | `02_migracion` | Preflight (`01` + bloque `$preflight$`) | `04_rollback` |
|----|----------------|------------------------------------------|---------------|
| 098 | Índice único parcial `moderation_reports_open_unique`; función `submit_moderation_report(text, uuid, text, text) RETURNS uuid` (D3, D4); `REVOKE … ; GRANT EXECUTE TO authenticated` | Sin duplicados abiertos existentes (si los hay, aborta y lista); `moderation_reports` con el CHECK de `target_type` esperado | `DROP FUNCTION`, `DROP INDEX` |
| 103 | `get_my_reports() RETURNS TABLE(id uuid, target_type text, target_label text, reason text, public_status text, created_at timestamptz)`; `target_label` = `missions.title` / `profiles.nickname` con `COALESCE` a "Misión no disponible" / "Usuario no disponible"; filtro `reporter_id = auth.uid()`, `is_active_account()` | Columnas de `moderation_reports` | `DROP FUNCTION` |
| 074 | `ALTER TABLE applications DROP CONSTRAINT <nombre real>`, `ADD CONSTRAINT applications_status_check CHECK (status IN (<lista real>, 'Abandonado'))`; tabla `mission_abandonments` + RLS (SELECT propio o publicador de la misión, sin INSERT/UPDATE/DELETE de clientes) + `active_account_required_mission_abandonments`; función `abandon_mission(uuid)` | Nombre y definición del CHECK, trigger `enforce_application_client_write` y grants por columna **iguales a la inspección §5**; si difieren, aborta | Si existen filas `Abandonado`: aborta con aviso (o las pasa a `Rechazado` con flag explícito); restaura el CHECK original; `DROP FUNCTION`, `DROP TABLE mission_abandonments` |
| 073 | Tabla `mission_panic_alerts` (CHECK de `status`, `lat` −90..90, `lon` −180..180, `accuracy_m ≥ 0`, índice `(status, created_at DESC)`) + RLS (SELECT solo `moderator`, sin escritura de clientes) + `active_account_required_mission_panic_alerts`; funciones `send_panic_alert(uuid, double precision, double precision, double precision) RETURNS uuid` y `get_open_panic_alerts()` (solo `moderator`) | `user_notifications` con `title`/`message` | `DROP FUNCTION` ×2, `DROP TABLE` |
| 012 | Tabla `account_deactivations` + RLS sin políticas permisivas para clientes + `active_account_required_account_deactivations`; `CREATE OR REPLACE is_active_account()` (agrega `NOT EXISTS account_deactivations`); `CREATE OR REPLACE get_my_account_status()` (`'Desactivada'` primero); `deactivate_account_internal(uuid, uuid, uuid)` (sin grant), `deactivate_my_account()`, `moderator_deactivate_account(uuid, text)`; política `avatars_delete_own` en `storage.objects` | Guarda en `01` la salida de `pg_get_functiondef` de `is_active_account` y `get_my_account_status` (base del rollback); `moderation_sanctions.sanction_type` sin CHECK que rechace el valor nuevo | Restaura ambas funciones con su definición original; `DROP` de las tres funciones, la política y la tabla. Las anonimizaciones no se revierten |

Esqueleto común de RPC:

```sql
CREATE OR REPLACE FUNCTION public.abandon_mission(p_application_id uuid)
RETURNS void LANGUAGE plpgsql SECURITY DEFINER SET search_path = '' AS $$
DECLARE v_app record; v_title text; v_nick text;
BEGIN
    IF auth.uid() IS NULL OR NOT public.is_active_account() THEN
        RAISE EXCEPTION 'Sesión no válida' USING ERRCODE = '42501';
    END IF;
    SELECT a.*, m.status AS mission_status, m.publisher_id, m.title INTO v_app
      FROM public.applications a JOIN public.missions m ON m.id = a.mission_id
     WHERE a.id = p_application_id FOR UPDATE OF a;
    IF NOT FOUND OR v_app.solver_id <> auth.uid() THEN
        RAISE EXCEPTION 'Esta postulación no te pertenece' USING ERRCODE = 'P0001';
    END IF;
    IF v_app.status <> 'Aceptado' OR v_app.mission_status <> 'En progreso' THEN
        RAISE EXCEPTION 'Solo puedes abandonar una misión en progreso' USING ERRCODE = 'P0001';
    END IF;
    UPDATE public.applications SET status = 'Abandonado' WHERE id = p_application_id;
    INSERT INTO public.mission_abandonments (application_id, mission_id, solver_id) VALUES (...);
    INSERT INTO public.user_notifications (user_id, title, message) VALUES (v_app.publisher_id,
        'Un participante abandonó la misión', format('%s abandonó la misión «%s»', v_nick, v_app.title));
END $$;
REVOKE ALL ON FUNCTION public.abandon_mission(uuid) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.abandon_mission(uuid) TO authenticated;
```

Nota: el `UPDATE` dentro de un `SECURITY DEFINER` pasa por el trigger `enforce_application_client_write()`; la inspección §5 debe confirmar que el trigger permite al definidor (owner) el cambio a `Abandonado`. Si no, el `02` ajusta el trigger **solo** con la rama mínima, y el `03` verifica que el resto de su comportamiento sigue igual.

## File Changes

Base `app/src/main/java/com/groovycow/misionessecundarias/`. PR entre paréntesis.

| Archivo | Acción | Descripción |
|---------|--------|-------------|
| `ui/components/SignOutConfirmDialog.kt` | Create (A) | Diálogo sin estado, título/mensaje parametrizables, `isLoading` |
| `ui/moderation/ModeratorSignOutViewModel.kt` | Create (A) | `requestSignOut/dismiss/confirm`, evento `SignedOut` |
| `ui/admin/AdminPanelScreen.kt`, `ui/moderation/ModerationReportsScreen.kt` | Modify (A, F) | Ícono "Cerrar sesión" (A); sección "Alertas de emergencia" (F) |
| `ui/settings/SettingsScreen.kt` | Modify (A, D, G) | Confirmación de cierre (A), "Mis reportes" (D), "Eliminar / Desactivar cuenta" (G) |
| `ui/navigation/AppNavigation.kt` | Modify (A, D, E, G) | Salida a Login (A), destino `MyReports` (D), `onLeftMission` (E), rama `Desactivada` y avisos (G) |
| `domain/model/Report.kt` | Create (B) | `ReportTarget` (`Mission(id)`, `User(id)`), `ReportReason`, `NewReport` |
| `domain/validation/ReportValidator.kt` | Create (B) | D3 |
| `domain/usecase/SubmitReportUseCase.kt` | Create (B) | Valida y delega |
| `domain/repository/ModerationRepository.kt`, `data/repository/ModerationRepositoryImpl.kt` | Modify (B, D, G) | `submitReport`, `getMyReports`, `deactivateReportedUser`; actualizar fakes de prueba existentes |
| `ui/reports/ReportSheet.kt`, `ui/reports/ReportViewModel.kt` | Create (B) | `ModalBottomSheet` compartido |
| `ui/missions/MissionDetailScreen.kt` | Modify (B) | Menú ⋮ con "Reportar misión" (avisar a Alex) |
| `ui/profile/publicprofile/PublicProfileSheet.kt` | Modify (C) | "Reportar usuario" (oculto en perfil propio) |
| `domain/model/MyReport.kt` | Create (D) | `MyReport`, `PublicReportStatus.fromDb` |
| `domain/usecase/GetMyReportsUseCase.kt`, `ui/reports/MyReportsScreen.kt`, `ui/reports/MyReportsViewModel.kt` | Create (D) | Lista, vacío, error/reintentar, pull-to-refresh |
| `domain/repository/ApplicationRepository.kt`, `data/repository/ApplicationRepositoryImpl.kt` | Modify (E) | `abandonMission(applicationId)` (rpc) |
| `domain/usecase/AbandonMissionUseCase.kt`, `ui/missions/live/AbandonMissionViewModel.kt` | Create (E) | D8, D10 |
| `ui/missions/live/ProgressSignalSections.kt` (`SolverLiveActions`), `ui/applications/MyApplicationsScreen.kt` | Modify (E, F) | Botón "Abandonar misión" + callback (E); `PanicButton` (F) (avisar a Jojhan) |
| `domain/model/PanicAlert.kt`, `domain/model/GeoPoint.kt` | Create (F) | Modelos |
| `domain/repository/{EmergencyRepository,LocationProvider}.kt`, `data/repository/EmergencyRepositoryImpl.kt`, `data/location/FusedLocationProvider.kt` | Create (F) | D15, D16 |
| `domain/usecase/{SendPanicAlert,GetPanicAlerts}UseCase.kt`, `ui/safety/PanicButton.kt`, `ui/safety/PanicViewModel.kt`, `ui/moderation/PanicAlertsViewModel.kt` | Create (F) | D17 |
| `ui/missions/live/LiveMissionPanelScreen.kt` | Modify (F) | `PanicButton` del publicador (avisar a Alex/Jojhan) |
| `gradle/libs.versions.toml`, `app/build.gradle.kts` | Modify (F) | `play-services-location` |
| `domain/model/AccountStatus.kt` | Create (G) | `ACTIVA`, `SUSPENDIDA`, `DESACTIVADA` + `fromDb` |
| `domain/repository/AccountAccessRepository.kt`, `data/repository/AccountAccessRepositoryImpl.kt` | Modify (G) | `+deactivateMyAccount()` (avisar a ssxm11) |
| `domain/usecase/{GetAccountStatus,DeactivateAccount}UseCase.kt` | Create (G) | D11, D12 |
| `domain/usecase/GetMyAccountStatusUseCase.kt` | Modify (G) | Delega en `AccountStatus`, contrato `Boolean` intacto |
| `domain/repository/ProfileRepository.kt`, `data/repository/ProfileRepositoryImpl.kt` | Modify (G) | `deleteMyPhoto()` (D14) |
| `ui/settings/DeactivateAccountDialog.kt`, `ui/settings/DeactivateAccountViewModel.kt` | Create (G) | Advertencia + contraseña |
| `ui/auth/SessionViewModel.kt` | Modify (G) | Rama `DESACTIVADA` en `checkAccountAccess`/`refreshAccountAccess` |
| `ui/moderation/ReportedUserDetailScreen.kt` (+ su VM) | Modify (G) | Acción "Desactivar cuenta" con motivo (avisar a ssxm11) |
| `di/*Module.kt` | Modify (A–G) | Registros de VMs, casos de uso y repositorios nuevos |
| `supabase/changes/2026-12-XX_hu{098,103,074,073,012}_0{1,2,3,4}_*.sql`, `supabase/schema.sql` | Create/Modify (B, D, E, F, G) | Ver "SQL por HU" |

## Interfaces / Contracts

```kotlin
sealed interface ReportTarget { val id: String
    data class Mission(override val id: String) : ReportTarget   // target_type 'Misión'
    data class User(override val id: String) : ReportTarget }    // target_type 'Usuario'
enum class ReportReason(val label: String, val forMission: Boolean, val isHighPriority: Boolean) { /* D2 */ ;
    companion object { fun forTarget(target: ReportTarget): List<ReportReason> } }
data class NewReport(val target: ReportTarget, val reason: ReportReason?, val details: String)
enum class PublicReportStatus(val label: String) { RECIBIDO("Recibido"), EN_REVISION("En revisión por moderación"), RESUELTO("Resuelto");
    companion object { fun fromDb(value: String): PublicReportStatus } }
data class MyReport(val id: String, val targetType: String, val targetLabel: String, val reason: String,
    val status: PublicReportStatus, val createdAt: String)
data class GeoPoint(val lat: Double, val lon: Double, val accuracyM: Double?)
data class PanicAlert(val id: String, val missionId: String, val missionTitle: String, val userNickname: String,
    val location: GeoPoint?, val createdAt: String)
enum class AccountStatus { ACTIVA, SUSPENDIDA, DESACTIVADA; companion object { fun fromDb(value: String): AccountStatus } }

interface ModerationRepository { /* existentes … */
    suspend fun submitReport(report: NewReport)                         // rpc submit_moderation_report
    suspend fun getMyReports(): List<MyReport>                          // rpc get_my_reports
    suspend fun deactivateReportedUser(reportId: String, reason: String) } // rpc moderator_deactivate_account
interface ApplicationRepository { /* existentes … */ suspend fun abandonMission(applicationId: String) }
interface EmergencyRepository {
    suspend fun sendPanicAlert(missionId: String, location: GeoPoint?): String
    suspend fun getOpenPanicAlerts(): List<PanicAlert> }
interface LocationProvider { suspend fun currentLocation(): GeoPoint? }   // null sin permiso/señal/timeout
interface AccountAccessRepository { suspend fun getMyAccountStatus(): String; suspend fun submitAppeal(reason: String)
    suspend fun deactivateMyAccount() }                                   // rpc deactivate_my_account
```

## Testing Strategy

| Layer | Qué | Cómo |
|-------|-----|------|
| Unit | `ReportValidator`, `ReportReason.forTarget`, `PublicReportStatus.fromDb`, `AccountStatus.fromDb` | Tablas de casos (9/10/500/501 caracteres, trim, "Otro"; Desestimado → Resuelto; valor desconocido) |
| Unit | Casos de uso: `SubmitReport`, `GetMyReports`, `AbandonMission`, `SendPanicAlert` (ubicación nula y timeout con `runTest` + tiempo virtual), `GetPanicAlerts`, `DeactivateAccount` (vacía, contraseña incorrecta sin RPC, fallo de foto ignorado, orden reauth → foto → rpc → signOut), `GetAccountStatus`, `GetMyAccountStatus` (no regresión del `Boolean`) | MockK, `coVerify(exactly = 0)` cuando falla la validación, `coVerifyOrder` |
| Unit | ViewModels: `ModeratorSignOut`, `Report`, `MyReports`, `AbandonMission`, `Panic`, `PanicAlerts`, `DeactivateAccount`, `SessionViewModel` (`DESACTIVADA` → Login + aviso, nunca `AccountAppeal`; `SUSPENDIDA` → apelación; `ACTIVA` → menú) | `MainDispatcherRule` + `StateFlow.value`; eventos con `SharedFlow` |
| Unit | Mapeo de errores del RPC en `*RepositoryImpl` (mensajes de negocio → `IllegalStateException`, `23505` → duplicado) | Funciones puras de mapeo |
| SQL | `03_verificacion_posterior` por HU; casos de no regresión de `is_active_account()` con usuarios activo/suspendido/desactivado | Ejecutados por el tech lead en el SQL Editor |
| Manual | Matriz en dispositivo: hojas, diálogos, permisos de ubicación, campana, panel en vivo con dos dispositivos | Sin pruebas Compose en JVM |

## Migration / Rollout

1. Aplicar lo pendiente del Sprint 2 (perfil, bucket `avatars`) y desplegar `login-telefono`. 2. PR A sin BD. 3. hu098 → PR B/C. 4. hu103 → PR D. 5. Inspección §5 (David la ejecuta y comparte) → escribir y aplicar hu074 → PR E. 6. hu073 → PR F. 7. hu012 (último: toca `is_active_account()`) → PR G. Rollback: `04_rollback` de cada HU en orden inverso (012 → 073 → 074 → 103 → 098) y revertir commits G→A.

## Open Questions

- [ ] Inspección §5: nombre y lista real del CHECK de `applications`, comportamiento del trigger `enforce_application_client_write` ante un `UPDATE` desde `SECURITY DEFINER`, y si `resolve_mission_surrender` cuenta solo `Aceptado` (Jojhan).
- [ ] Marcar una alerta de pánico como `Atendida`: la columna existe; la acción del moderador queda para un ajuste posterior con ssxm11 (la sección muestra solo `Abiertas`).
- [ ] ¿Un participante que abandona puede recibir strike (hu068)? Confirmar con Alex.
- [ ] `moderation_sanctions.sanction_type` acepta `'Desactivación de cuenta'` (texto libre en `schema.sql`; confirmar en BD real).
- [ ] Deudas reportadas al equipo, fuera de alcance: tablas sin `active_account_required_*`, `applications` no versionado, `admin` vs `moderator`, avisos al denunciante en `suspend_reported_user` y "Desestimado".
