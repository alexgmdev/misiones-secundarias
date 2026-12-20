# Tasks: Gamificación — XP, niveles y marcos coleccionables (HU-081 a HU-086)

Leyenda: EN = spec `experiencia-niveles`; MC = spec `marcos-coleccionables`. RED = test que falla primero; GREEN = implementación mínima. Ruta base Kotlin: `app/src/main/java/com/groovycow/misionessecundarias/` (tests en `app/src/test/...`). `schema.sql` NO se edita. **[COMPAÑERO]** = toca archivos de compañeros: cambios aditivos y avisar antes del PR.

> Desviación aprobada de la proposal: la fórmula de XP y la curva se prueban en SQL solo en `03` (D12); en Kotlin solo se prueba `LevelCalculator`.

## Fase 1: SQL (`supabase/changes/`) — 5 tareas
- [x] 1.1 `2026-12-10_hu081_01_verificacion_previa.sql`: `READ ONLY`; dependencias, objetos nuevos ausentes, sin UPDATE de cliente en `profiles`, triggers de `profiles`, `COMMENT` de `level`, vista previa agregada (EN: Servidor sin columnas).
- [x] 1.2 `..._02_migracion.sql` (a): preflight, `collectible_frames`, columnas `xp_total`/`equipped_frame`, `xp_events`, RLS, `REVOKE`, `COMMENT` (MC: Desbloqueo, UPDATE directo rechazado).
- [x] 1.3 `..._02_migracion.sql` (b): `xp_for_mission`, `level_for_xp`, `award_mission_xp`, trigger defensivo, 4 RPC, `$permissions$`, backfill, `notify pgrst` (EN: fórmula, idempotencia, backfill; MC: equipar/desequipar, RPC anónimo).
- [x] 1.4 `..._03_verificacion_posterior.sql`: un `SELECT` de una fila con `todo_ok`; `casos_nivel_ok` (tabla compartida) y `casos_xp_ok` (100/100/100/130/160 y 60/60/60/90/120).
- [x] 1.5 `..._04_rollback.sql`: drops, restaura `COMMENT`; documentar desactivación parcial (solo `DROP TRIGGER`).

## Fase 2: Dominio — 7 tareas
- [x] 2.1 RED `domain/model/LevelCalculatorTest`: tabla 0,199,200,499,500,1250,1399,1400,5400,11900,20900 (nivel, en nivel, para siguiente) + xp negativo (EN: Bordes, Varios niveles, Nivel 4).
- [x] 2.2 GREEN `domain/model/LevelCalculator.kt` + `LevelProgress` (`fraction`), KDoc.
- [x] 2.3 RED `CollectibleFrameTest` (`fromCode` válido/nulo/desconocido; niveles 3/5/10/15/20) y `PlayerProgressTest` (`isUnlocked` en 2/3/5/20, `EMPTY`) (MC: Desbloqueados/bloqueados, Sin marcos).
- [x] 2.4 GREEN `domain/model/CollectibleFrame.kt`, `PlayerProgress.kt` (con `PublicProgress`).
- [x] 2.5 `domain/repository/GamificationRepository.kt` (interfaz, KDoc).
- [x] 2.6 RED `domain/usecase/GamificationUseCasesTest`: `Result` éxito/fallo; `EquipFrameUseCase` bloqueado sin llamar al repo (`coVerify(exactly = 0)`); `GetPublicProgressUseCase` con lista vacía (MC: Marco bloqueado rechazado, Equipamiento, Retiro, Idempotente).
- [x] 2.7 GREEN `domain/usecase/GamificationUseCases.kt` (5 casos de uso).

## Fase 3: Datos y DI — 4 tareas
- [x] 3.1 RED `data/repository/GamificationErrorMapperTest`: P0001, 42501, función inexistente, red (MC: Código inexistente, Sin conexión; EN: Progreso sin conexión).
- [x] 3.2 GREEN `data/repository/GamificationErrorMapper.kt`.
- [x] 3.3 `data/repository/GamificationRepositoryImpl.kt`: DTO `@Serializable`, RPC `get_my_progress` (sin filas ⇒ `PlayerProgress.EMPTY`), `mark_xp_seen`, `equip_frame`, `unequip_frame`, `getPublicProgress` (sin red si vacío; fallo ⇒ mapa vacío) (EN: Servidor sin columnas aplicadas).
- [x] 3.4 `di/GamificationModule.kt` (repo, mapper, casos de uso, `BackpackViewModel`) y registro en `MisionesApp.kt`.

## Fase 4: Interfaz — 17 tareas
- [x] 4.1 RED `ui/profile/ProfileSummaryViewModelTest`: progreso, fallback `EMPTY`, `markXpSeen(xpTotal)` limpia `unseenXpBefore` y falla en silencio (EN: Sin repetir, Fallo al marcar).
- [x] 4.2 GREEN `ui/profile/ProfileSummaryViewModel.kt` (+ `di/ProfileModule.kt`).
- [x] 4.3 `ui/components/PixelXpBar.kt` (barra de 10 bloques).
- [x] 4.4 `ui/navigation/MainMenuScreen.kt`: `XpLevelCard(xpTotal, animateFromXp, onAnimationFinished)` con `Animatable` 1 200 ms y `LevelCalculator.progressFor` por frame (EN: Menú, Animación, Cruce de umbral, Backfill).
- [x] 4.5 `ui/navigation/AppNavigation.kt`: `MainMenuDestinationScreen` pasa progreso y `markXpSeen`.
- [x] 4.6 RED `ui/profile/me/MyProfileViewModelTest`: reemplazar `levelIsAlwaysLevelOne` por `levelComesFromProgress` y `levelFallsBackToOneWhenProgressFails` (EN: Nivel 4 con 350/500, Usuario nuevo).
- [x] 4.7 (botón MOCHILA añadido en el lote F; LEVEL_LABEL se conserva para PublicProfileSheet) GREEN `MyProfileViewModel.kt` (quita `LEVEL_LABEL`), `MyProfileSections.kt`, `MyProfileScreen.kt`: "Nivel 4 - 350 / 500 XP" + `PixelXpBar` + botón "MOCHILA".
- [x] 4.8 RED `ui/profile/backpack/BackpackViewModelTest`: carga, equipar, desequipar, bloqueado, error con reintento (MC: Equipar, Reemplazo, Retiro, Sin conexión).
- [x] 4.9 GREEN `ui/profile/backpack/BackpackViewModel.kt`.
- [x] 4.10 `ui/components/FramedAvatar.kt`: 5 paletas pixel, `unit = max(2.dp, size/24)`, `frame = null` ⇒ solo contenido (MC: Visible a otros, Sin marco).
- [x] 4.11 `ui/profile/backpack/BackpackScreen.kt`: 5 `PixelPanel`, "Se desbloquea en el nivel N", EQUIPAR/DESEQUIPAR, `PixelDialog` de error, vista previa con avatar propio (MC: Desbloqueados y bloqueados).
- [x] 4.12 `ui/navigation/ProfileNavigation.kt` + `AppNavigation.kt`: `Backpack(fromProfile)`, `COLLECTIONS → Backpack(false)`, `onOpenBackpack`, `onBackpackBack` (MC: Acceso desde dos puntos).
- [x] 4.13 `FramedAvatar` en menú (`AppNavigation`) y en Mi perfil (`MyProfileSections.kt`).
- [x] 4.14 **[COMPAÑERO]** RED+GREEN `PublicProfileViewModel` (`ui/missions`): progreso vía `GetPublicProgressUseCase`, fallo ⇒ nivel 1; `ui/profile/publicprofile/*` (`PublicProfileSheet`) con nivel real y `FramedAvatar`, reemplazando `LEVEL_LABEL` (EN: Perfil público de otro).
- [x] 4.15 **[COMPAÑERO]** `ui/missions/PublicProfileScreen.kt`: `FramedAvatar` alrededor del `AsyncImage`.
- [x] 4.16 **[COMPAÑERO]** RED+GREEN `ApplicantsViewModel(Test)`: mapa de progreso y fallback; `ui/missions/ApplicantCards.kt` `ApplicantAvatar` con `FramedAvatar` 48 dp.
- [x] 4.17 **[COMPAÑERO]** `domain/model/MissionApplicant.kt`, `ApplicantPublicProfile.kt`, `data/repository/ApplicationRepositoryImpl.kt`: quitar `level` (modelo y selects) (D11); ajustar `di/RepositoryModule.kt`.

## Fase 5: Verificación final — 5 tareas
- [x] 5.1 `bash ./gradlew :app:testDebugUnitTest` verde.
- [x] 5.2 `ktlintCheck` y `detekt` sin errores.
- [x] 5.3 `assembleDebug` (o CI en `dev/*` si no hay SDK).
- [ ] 5.4 Con SQL sin aplicar: la app muestra Nivel 1, sin marco y Mochila con error (EN: Servidor sin columnas).
- [ ] 5.5 Manual Gherkin HU-081..086 con SQL aplicado (`todo_ok = true`); verificar dos veces la misma participación; revisar el diff de archivos **[COMPAÑERO]**.
