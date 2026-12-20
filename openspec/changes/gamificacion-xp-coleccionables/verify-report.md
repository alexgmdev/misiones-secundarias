# Verification Report: gamificacion-xp-coleccionables

**Mode**: Strict TDD (runner `bash ./gradlew :app:testDebugUnitTest`) | **Fecha**: 2026-12-14

## Completeness
Tareas 1.1-4.17 [x] (34). Fase 5: 5.1-5.3 ejecutadas y marcadas [x]; 5.4 y 5.5 pendientes (manuales).

## Ejecución
- `bash ./gradlew :app:testDebugUnitTest ktlintCheck detekt assembleDebug` -> BUILD SUCCESSFUL, exit 0 (tareas UP-TO-DATE; resultados XML: 930 tests, 0 skipped, 0 failures/errors).
- ktlintCheck, detekt, assembleDebug: OK. Cobertura: no disponible.
- `git`: sin cambios en `supabase/schema.sql` ni `ui/moderation`.

## CRITICAL
1. `supabase/changes/2026-12-10_hu081_03_verificacion_posterior.sql`: el `SELECT` principal (línea ~69) no está envuelto en un CTE `detalle AS (...)` pero la línea 179 hace `FROM detalle AS d` -> error de sintaxis/relación inexistente; el script 03 (gate de la migración, `todo_ok`) no puede ejecutarse. Corrección: `), detalle AS (SELECT ... ) SELECT d.*, ... FROM detalle`.

## WARNING
1. Escenarios de fórmula XP, otorgamiento, idempotencia, backfill, desbloqueo con notificación, `equip_frame`/RPC anónimo y UPDATE directo solo tienen evidencia SQL (revisión estática); sin tests automáticos y 03 roto no verifica `award_mission_xp` de comportamiento (ni 105 XP remota 45 min, ni 350 XP -> Nivel 2 150/300 en la tabla compartida).
2. Composables sin test: XpLevelCard (animación), FramedAvatar en 5 puntos, navegación a Mochila (solo `XpPresentationTest` y VMs).
3. `GamificationRepositoryImpl` sin test (ruta MissingBackend -> EMPTY, `getPublicProgress` -> mapa vacío) y 5.4 sin ejecutar: con SQL sin aplicar `get_my_progress` devuelve EMPTY (Mochila carga sin error, todos bloqueados; el error solo aparece al equipar). Tasks 5.4 dice "Mochila con error": discrepancia menor.
4. Archivos de compañeros modificados (ApplicantsViewModel, ui/missions/PublicProfile*, PublicProfileSheet, ApplicationRepositoryImpl, MissionApplicant, ApplicantPublicProfile): aditivos con param opcional `= null`; avisar antes del PR.

## SUGGESTION
1. 04 rollback: sin guardas de existencia/confirmación de pérdida de XP; aceptable (documentado).
2. Añadir caso (350 -> 2, 150, 300) y (xp=1800 remota=105) a las tablas compartidas Kotlin/SQL.
3. Preflight de 02 exige `NOT has_table_privilege(...UPDATE)` para anon/authenticated: correcto con los GRANT de columna actuales; si Supabase concede UPDATE de tabla por defecto, el preflight detendrá la instalación (comportamiento deseado).

## Revisión SQL (estática)
- 02: BEGIN/COMMIT, lock_timeout, preflight (no re-ejecutable, por diseño), trigger creado ANTES del backfill, backfill re-ejecutable (ON CONFLICT DO NOTHING), SECURITY DEFINER + `search_path=''` en las 8 funciones, REVOKE a PUBLIC/anon/authenticated y GRANT solo a authenticated en las 4 RPC, RLS sin políticas, trigger defensivo con EXCEPTION, bloque `$permissions$` final. Sin errores de sintaxis detectados. `level_for_xp` coincide con `50·(L-1)·(L+2)`.
- 01: READ ONLY, correcto. 04: orden correcto (trigger, funciones, columnas, tablas, comment), completo.
- Kotlin vs SQL: `get_my_progress` (xp_total, equipped_frame, unseen_xp_before), `mark_xp_seen(p_up_to_xp)`, `equip_frame(p_code)`, `unequip_frame` coinciden exactamente. LevelCalculator (sqrt + corrección por bucles) coincide con la tabla compartida (LevelCalculatorTest + casos_nivel).
- Koin: ProfileModule (PublicProfileViewModel 3 get, MyProfileViewModel 2, ProfileSummaryViewModel 3), RepositoryModule (ApplicantsViewModel 5, missions.PublicProfileViewModel 2), GamificationModule (BackpackViewModel 4) resolubles; usecases opcionales pasados por Koin. `gamificationModule` registrado en MisionesApp.

## Cobertura de escenarios (43)
experiencia-niveles (23): 7 COMPLIANT (bordes, varios niveles, Nivel 4 350/500, usuario nuevo, perfil público, progreso sin conexión, fallo al marcar), 11 PARTIAL (fórmula x5 solo SQL 03 roto; un nivel 350; menú; sin columnas; animación x3), 5 solo estáticos SQL (XP automática, publicador, doble verificación, backfill, UPDATE directo).
marcos-coleccionables (20): 5 COMPLIANT, 7 PARTIAL, 8 solo SQL estático (desbloqueo x5, desequipar idempotente, protegida x2).
Total: 12 compliant / 18 partial / 13 SQL-estático-sin-test / 0 failing.

## Pendientes manuales
5.4 (app con SQL sin aplicar), 5.5 (Gherkin HU-081..086 con SQL aplicado, doble verificación, revisar diff de compañeros), aplicar SQL 01->02->03 (tras corregir 03) en Supabase.

## Verdict
FAIL (1 CRITICAL: script 03 inválido). Código Kotlin: PASS.

## Corrección posterior (2026-12-14)
- CRITICAL 1 resuelto: `2026-12-10_hu081_03_verificacion_posterior.sql` ahora define el CTE `detalle` (`), detalle AS ( SELECT ... )`) antes del `SELECT d.*, ... AS todo_ok FROM detalle AS d` final. Revisado: las 16 columnas usadas en `todo_ok` existen en `detalle`; paréntesis balanceados (el único desbalance es el literal `'OBSOLETA (HU-081%'`).
- Pendiente: ejecutar 01 → 02 → 03 en Supabase y confirmar `todo_ok = true`; tareas manuales 5.4 y 5.5.
