# Proposal: Gamificación — XP, niveles y marcos coleccionables (HU-081 a HU-086)

## Intent

Hoy el nivel es decorativo: `XpLevelCard()` del menú principal está fija ("NIVEL 1", "340 / 500 XP"), `MyProfileUiState.LEVEL_LABEL = "Nivel 1"` se muestra en Mi perfil y en `PublicProfileSheet`, y `profiles.level` (texto legacy de HU-042/043) no lo calcula nadie. `MainMenuDestination.COLLECTIONS` ("Mochila") cae en `Placeholder`. Este change da sentido a la participación verificada (HU-067): el solucionador gana XP al completar una misión, sube de nivel, desbloquea marcos pixel para su foto y puede equiparlos o retirarlos. Todo el cálculo vive en el servidor para que no se pueda falsear desde el cliente.

## Scope

### In Scope
- **HU-081:** XP automática al verificar la participación. Fórmula: base **100 (campo) / 60 (remota)** + **1 XP por minuto real** (`mission_lifecycle_times.completed_at - started_at`, HU-072) con tope **+60**; sin duración, solo la base (rango 60–160). Solo el solucionador con fila en `mission_participation_verifications`. Al volver al menú, la barra se anima desde el XP anterior hasta el nuevo (y "sube de nivel" si cruza el umbral).
- **HU-082:** marcos por nivel — 3 Madera, 5 Bronce, 10 Plata, 15 Oro, 20 Diamante. Al cruzar un umbral se desbloquean solos (se derivan del nivel) y se inserta una notificación en `user_notifications` ("¡Desbloqueaste el Marco de Bronce!"), visible en la bandeja y el badge existentes.
- **HU-083:** pantalla **Mochila de Coleccionables** desde Mi perfil (nuevo destino en `ProfileNavigation`) y desde el atajo "Mochila" del menú principal; muestra los cinco marcos, desbloqueados vs bloqueados ("Se desbloquea en el nivel N").
- **HU-084:** nivel y barra de progreso reales en Mi perfil ("Nivel 4 - 350 / 500 XP"), en `PublicProfileSheet` y en la tarjeta del menú.
- **HU-085 / HU-086:** botones **Equipar** / **Desequipar** en la Mochila vía RPC; el marco equipado se dibuja alrededor de la foto donde se muestra el perfil de alguien.

### Out of Scope
- Marcos por logros (no por nivel) y cualquier otro coleccionable (insignias, títulos).
- XP para el publicador, por reseñas o por otras acciones; penalizaciones o pérdida de XP.
- Imágenes de marcos: se dibujan en Compose como bordes pixel.
- Notificaciones push.
- Ranking o tabla de líderes.
- Corregir el desfase de `schema.sql` respecto a `supabase/changes/` (falta HU-067/068/071/072): se reporta, no se arregla aquí.

## Capabilities

### New Capabilities
- `experiencia-niveles`: fórmula de XP, curva de niveles, otorgamiento idempotente en servidor, progreso en perfil/menú y animación de XP nueva (HU-081, HU-084).
- `marcos-coleccionables`: catálogo, desbloqueo por nivel con notificación, Mochila, equipar/desequipar y dibujo del marco (HU-082, HU-083, HU-085, HU-086).

### Modified Capabilities
- None (no hay specs en `openspec/specs/`).

## Approach

**Curva de niveles (aprobada):** pasar del nivel N al N+1 cuesta `100·(N+1)` XP (200, 300, 400…); nivel 1 con 0 XP. El nivel se **deriva** de `xp_total` con una función pura en dominio (`LevelCalculator`, probada con TDD) y su espejo SQL para el desbloqueo.

**Servidor (supabase/changes/2026-12-XX_hu081…hu085_0{1..4}_*.sql):**
- `profiles`: columnas `xp_total INT NOT NULL DEFAULT 0` y `equipped_frame TEXT NULL` (CHECK contra el catálogo). Sin GRANT UPDATE al cliente: solo cambian vía funciones `SECURITY DEFINER`. Lectura pública heredada (`USING (true)`), así otros usuarios ven nivel y marco.
- Ledger `xp_events(id, user_id, application_id UNIQUE, mission_id, xp, xp_before, xp_after, created_at, seen_at)`: evita duplicados y guarda el "desde" de la animación.
- Trigger `AFTER INSERT ON mission_participation_verifications` (`SECURITY DEFINER`, `SET search_path = ''`): calcula XP, inserta en `xp_events` (`ON CONFLICT DO NOTHING`), suma a `profiles.xp_total` y, si cruza umbrales de marco, inserta las notificaciones. No se toca la firma de `verify_mission_participation`.
- RPC (con `REVOKE` a `PUBLIC`/`anon` y `GRANT EXECUTE` a `authenticated`): `get_my_progress()` (xp_total, nivel, XP nueva no vista: `xp_before` mínimo pendiente), `mark_xp_seen()`, `equip_frame(p_code)` (valida nivel ≥ requerido), `unequip_frame()`.
- Scripts con la convención del equipo: `01_verificacion_previa`, `02_migracion` (con preflight), `03_verificacion_posterior` (un único SELECT con `todo_ok`), `04_rollback`. **No se edita `schema.sql`**: depende de tablas de HU-067/072 que ahí no existen; se deja anotado como deuda.

**Columna legacy `profiles.level`:** la app deja de leerla y usa el nivel derivado de `xp_total`; la columna **no se borra** (pertenece a HU-042/043, sin dueño claro) y se marca obsoleta con `COMMENT`. Su eliminación queda para otro change coordinado.

**App (capas vigentes, repos lanzan / casos de uso `Result<T>`, Koin):**
- Dominio: `PlayerProgress`, `CollectibleFrame` (enum con código, nombre, nivel requerido), `LevelCalculator`; `ProgressRepository`; casos de uso `GetMyProgress`, `MarkXpSeen`, `EquipFrame`, `UnequipFrame`.
- UI: `XpLevelCard` parametrizada + animación (`animateFloatAsState` desde `xp_before`; al terminar llama `mark_xp_seen`); `ProfileSummaryViewModel.refresh` ya se ejecuta en cada entrada al menú. `BackpackScreen` + `BackpackViewModel`. `FramedAvatar` (composable común que envuelve la foto) aplicado en: menú principal (`ProfileAvatar`), Mi perfil (`PixelAvatarBlock`), `PublicProfileSheet`, `PublicProfileScreen` y `ApplicantCards`. Fuera: `InitialProfileScreen`, Editar perfil y el panel en vivo con iniciales.
- Se reemplaza `LEVEL_LABEL` y su test `levelIsAlwaysLevelOne`.

## Affected Areas

| Area | Impact | Description |
|------|--------|-------------|
| `domain/model`, `domain/repository`, `domain/usecase` | New | `PlayerProgress`, `CollectibleFrame`, `LevelCalculator`, `ProgressRepository`, casos de uso de progreso y marcos |
| `domain/model/MissionApplicant`, `ApplicantPublicProfile` | Modified | `level: String?` → `xpTotal` / `equippedFrame` |
| `data/repository` | New/Modified | `ProgressRepositoryImpl`; `ApplicationRepositoryImpl` y repos de perfil seleccionan `xp_total, equipped_frame` en lugar de `level` |
| `ui/navigation/MainMenuScreen`, `AppNavigation`, `ProfileNavigation` | Modified | `XpLevelCard` real + animación; `COLLECTIONS` → Mochila; destino `Backpack` |
| `ui/profile/me`, `ui/profile/publicprofile`, `ui/missions/PublicProfileScreen`, `ui/applications` (`ApplicantCards`) | Modified | Nivel real y `FramedAvatar` |
| `ui/profile/backpack/` (nuevo), `ui/components/FramedAvatar` | New | Mochila y marcos pixel |
| `di/` | Modified | Registro de repositorio, casos de uso y VM |
| `supabase/changes/2026-12-XX_hu08{1,2,5}_0{1..4}_*.sql` | New | Columnas, `xp_events`, trigger, RPC, rollback |

## Risks

| Risk | Likelihood | Mitigation |
|------|------------|------------|
| SQL no aplicado en la BD compartida (el tech lead lo aplica a mano) | High | Scripts autocontenidos con preflight y verificación; la app trata `xp_total` ausente como nivel 1 sin romper |
| Trigger falla y bloquea la verificación de HU-067 | Med | Trigger defensivo (sin excepciones por duración nula o perfil faltante); `03_verificacion_posterior` prueba una verificación completa; rollback elimina solo el trigger |
| XP duplicada o inflada | Low | `UNIQUE(application_id)` en `xp_events` + `ON CONFLICT DO NOTHING`; columnas sin GRANT UPDATE |
| Conflictos en archivos de compañeros (`ApplicantCards`, `PublicProfileScreen`, `ApplicationRepositoryImpl`) | Med | Cambios mínimos y aditivos; avisar antes del PR |
| Quitar la lectura de `profiles.level` rompe código de otro equipo | Low | La columna se conserva; solo cambia lo que lee la app |
| Animación repetida o perdida entre dispositivos | Low | Estado "visto" en servidor (`seen_at`), no local |

## Rollback Plan

- **App:** un commit por HU; revertir en orden inverso. Sin datos locales que migrar.
- **BD:** `04_rollback.sql` elimina el trigger, las RPC, `xp_events` y las columnas `xp_total` / `equipped_frame`. Las notificaciones de marco ya entregadas se conservan (son inofensivas) o se borran por título si el tech lead lo pide. `profiles.level` nunca se toca, así que no hay nada que restaurar.
- Desactivación parcial: eliminar solo el trigger detiene el otorgamiento sin perder XP acumulada.

## Dependencies

- HU-067 (`mission_participation_verifications`, `verify_mission_participation`) y HU-072 (`mission_lifecycle_times`) aplicadas en la BD compartida.
- Tech lead aplica los scripts y comparte el resultado de `03_verificacion_posterior`.
- Bandeja de `user_notifications` existente (sin cambios de cliente).

## Success Criteria

- [ ] Gherkin de HU-081..086 verificados en dispositivo (incluido "Nivel 5 → Marco de Bronce" y "Nivel 4 - 350 / 500 XP").
- [ ] Verificar dos veces la misma participación otorga XP una sola vez.
- [ ] `LevelCalculator` y la fórmula de XP con pruebas unitarias en los bordes (0, 199, 200, 160 XP máx., duración nula).
- [ ] `equip_frame` rechaza un marco bloqueado; el marco equipado se ve en los cinco puntos acordados.
- [ ] `ktlintCheck detekt testDebugUnitTest assembleDebug` en verde; `03_verificacion_posterior` devuelve `todo_ok = true`.

## Decisiones resueltas (antes Open Questions)

- **Retroactividad (aprobado 2026-12-10):** sí. `02_migracion` hace backfill de XP para las participaciones verificadas antes de la migración, con `seen_at` ya marcado (sin animación) y sin notificaciones; los marcos alcanzados quedan desbloqueados en la Mochila sin aviso.
- **`profiles.level` (aprobado 2026-12-10):** se deja obsoleta (COMMENT) y la app deja de leerla; su borrado queda para un change posterior coordinado con el equipo.
