# Design: Gamificación — XP, niveles y marcos coleccionables (HU-081 a HU-086)

> Supera las 800 palabras: incluye DDL, tres diagramas de secuencia y la tabla de casos compartida entre SQL y Kotlin (regla `design` de `openspec/config.yaml`). Base: `dev/david-chicaiza` @ `4d053f5`. Specs (en paralelo): `specs/experiencia-niveles/spec.md`, `specs/marcos-coleccionables/spec.md`.

## Technical Approach

Todo el cálculo que **escribe** progreso vive en el servidor: un trigger `AFTER INSERT` sobre `mission_participation_verifications` (HU-067) llama a una función interna idempotente que suma XP, registra el evento en el ledger `xp_events` y notifica marcos nuevos. El cliente solo **lee** (`get_my_progress()` y columnas públicas de `profiles`) y pide cambios por RPC (`mark_xp_seen`, `equip_frame`, `unequip_frame`). El nivel nunca se guarda: se deriva de `xp_total` con `public.level_for_xp(int)` en SQL y `LevelCalculator` en Kotlin, verificados con la **misma tabla de casos**. App en las capas vigentes: repos lanzan, casos de uso `Result<T>`, ViewModels con `StateFlow`, Koin, navegación manual. Ninguna consulta existente agrega columnas nuevas: el progreso se lee en llamadas aparte para que la app funcione (nivel 1, sin marco) aunque el SQL aún no esté aplicado.

## Architecture Decisions

| # | Decisión | Rechazado | Rationale |
|---|----------|-----------|-----------|
| D1 | Curva: N→N+1 cuesta `100·(N+1)`; XP acumulada para llegar al nivel L = `50·(L−1)·(L+2)`. `level_for_xp` con bucle entero (sin `sqrt`) | Fórmula cerrada con raíz | Sin errores de coma flotante en los bordes; los niveles útiles son < 50 iteraciones |
| D2 | Catálogo en tabla `collectible_frames(code PK, name, required_level UNIQUE)` sembrada con 5 filas; `profiles.equipped_frame` con **FK** a `code`. Espejo en Kotlin: `enum CollectibleFrame` | `CASE` en funciones + `CHECK` de lista | La FK reemplaza el CHECK, el nombre de la notificación sale del JOIN y `03` compara catálogo vs enum. Agregar un marco = INSERT + valor de enum |
| D3 | **Sin tabla `user_frames`**: desbloqueado ⇔ `level_for_xp(xp_total) ≥ required_level` | Persistir desbloqueos | La XP nunca baja (sin penalizaciones, fuera de alcance), así que derivar es equivalente y no puede desincronizarse; el backfill no necesita poblar nada extra |
| D4 | Lógica única `public.award_mission_xp(p_application_id uuid, p_retroactive boolean) RETURNS int` usada por el trigger (`false`) y por el backfill (`true`: `seen_at = now()` y sin notificaciones) | Lógica duplicada en trigger y script | Un solo camino probado; el backfill se puede re-ejecutar para reconciliar |
| D5 | Trigger **defensivo**: `BEGIN … EXCEPTION WHEN OTHERS THEN RAISE WARNING … END` alrededor de `award_mission_xp` | Propagar el error | La acreditación de HU-067 es el hecho de negocio principal; perder XP es recuperable (D4 + chequeo `verificaciones_sin_xp` en `03`), bloquear la verificación no lo es. Costo: un subtransaction por verificación (despreciable) |
| D6 | Concurrencia: `SELECT xp_total … FOR UPDATE` del perfil antes de insertar el evento; idempotencia por `xp_events.application_id UNIQUE` + `ON CONFLICT DO NOTHING` | Advisory locks | Dos verificaciones simultáneas del mismo usuario se serializan y `xp_before` queda encadenado |
| D7 | `xp_events.application_id` **sin FK** (ledger histórico); `mission_id` FK `ON DELETE SET NULL`; `user_id` FK `ON DELETE CASCADE` | FK en cascada a `applications` | Borrar una postulación no debe dejar `xp_total` sin respaldo ni restar XP |
| D8 | `get_my_progress()` devuelve `xp_total, equipped_frame, unseen_xp_before` (mínimo `xp_before` con `seen_at IS NULL`); `mark_xp_seen(p_up_to_xp int)` marca solo eventos con `xp_after ≤ p_up_to_xp` | `mark_xp_seen()` sin parámetro | Un evento que llegue entre la lectura y la marca no se pierde: se anima en la siguiente entrada |
| D9 | `equip_frame(p_code text)` valida sesión, existencia y nivel (`RAISE EXCEPTION 'Este marco aún está bloqueado' USING ERRCODE = 'P0001'`); `unequip_frame()` pone `NULL`. Ambas `RETURNS void` | UPDATE directo con política | Columnas sin `GRANT UPDATE`: el cliente no puede falsear XP ni marco |
| D10 | Lectura del progreso ajeno con consulta separada `profiles?select=id,xp_total,equipped_frame&id=in.(…)` (hereda `GRANT SELECT` de tabla + política `USING (true)`); fallos → mapa vacío | Agregar columnas a `PUBLIC_COLUMNS` y al embed de postulantes | Si el SQL no está aplicado, PostgREST falla con columna inexistente y rompería el perfil entero. La consulta aparte degrada a "Nivel 1, sin marco" |
| D11 | Se elimina `level` de los selects de `ApplicationRepositoryImpl` y de `ApplicantProfile`/`ApplicantPublicProfile`; `COMMENT` de obsolescencia en `profiles.level` | Borrar la columna | Decisión aprobada; la columna es de HU-042/043 |
| D12 | Fórmula de XP **solo en SQL** (`xp_for_mission`), probada con casos en `03`; Kotlin no la replica | Espejo `MissionXpFormula` en dominio | La app nunca calcula XP (muestra `xp_after − xp_before`); un espejo sería código muerto. Ajusta el criterio de éxito de la proposal: la fórmula se prueba en `03`, `LevelCalculator` en JUnit |
| D13 | Animación: `Animatable` sobre XP **total** desde `unseen_xp_before` hasta `xp_total` (1 200 ms); cada frame se deriva `LevelCalculator.progressFor(xpAnimada)`, así la barra "da la vuelta" y la etiqueta cambia sola al cruzar el umbral. Al terminar → `markXpSeen(xpTotal)` | Animar solo la fracción de la barra | Un único estado animado cubre subidas de uno o varios niveles |
| D14 | `FramedAvatar` envuelve cualquier contenido (cuadrado o circular): el marco siempre es cuadrado y pixel, dibujado con `drawBehind` en una rejilla de "píxeles" de `unit = max(2.dp, size/24)`; grosor `3·unit` | Imágenes o `Modifier.border` | Sin assets (fuera de alcance); coherente con `pixelBlock` de PixelKit; escala de 48 dp a 148 dp |
| D15 | Mochila como `ProfileFlowDestination.Backpack(fromProfile: Boolean)`; `COLLECTIONS` del menú → `Backpack(false)`; botón en Mi perfil → `Backpack(true)` | Destino en `AppDestination` | Es parte del flujo de perfil (D12 de perfil-configuracion); el booleano decide a dónde vuelve |
| D16 | Módulo Koin nuevo `gamificationModule` (`di/GamificationModule.kt`) registrado en `MisionesApp` | Agregar a `ProfileModule`/`RepositoryModule` | Menos conflictos con compañeros; los VMs existentes solo cambian su `viewModel { … }` |

## SQL (`supabase/changes/`)

| Archivo | Contenido |
|---------|-----------|
| `2026-12-10_hu081_01_verificacion_previa.sql` | `BEGIN TRANSACTION READ ONLY`. Existen `mission_participation_verifications`, `mission_lifecycle_times`, `missions.modality`, `user_notifications`, `profiles.level` (tipo y `COMMENT` actual, para el rollback); no existen los objetos nuevos; `authenticated` **no** tiene UPDATE/INSERT de tabla en `profiles`; triggers existentes en `profiles`; conteo de verificaciones a reconciliar y vista previa agregada (usuarios, XP total a otorgar). Sin datos personales |
| `2026-12-10_hu081_02_migracion.sql` | `BEGIN; SET LOCAL lock_timeout = '5s'`; `DO $preflight$` (lo anterior + propietario con `rolsuper`/`rolbypassrls`/dueño como en HU-067; objetos nuevos ausentes ⇒ no reinstala); DDL; funciones; trigger; backfill; `COMMENT`; `REVOKE`/`GRANT`; `DO $permissions$`; `notify pgrst, 'reload schema'`; `COMMIT` |
| `2026-12-10_hu081_03_verificacion_posterior.sql` | `READ ONLY`; CTEs y **un único `SELECT` de una fila** con columnas de detalle y `todo_ok` |
| `2026-12-10_hu081_04_rollback.sql` | `DROP TRIGGER`, funciones, `xp_events`, `ALTER TABLE profiles DROP COLUMN equipped_frame, xp_total`, `collectible_frames`; restaura el `COMMENT` anotado en `01`. Las notificaciones entregadas se conservan. Desactivación parcial documentada: solo `DROP TRIGGER hu081_award_xp_on_verification` |

### DDL (02)

```sql
CREATE TABLE public.collectible_frames (
    code text PRIMARY KEY CHECK (code ~ '^[a-z]{2,20}$'),
    name text NOT NULL,
    required_level int NOT NULL UNIQUE CHECK (required_level >= 2)
);
INSERT INTO public.collectible_frames VALUES
  ('madera','Marco de Madera',3), ('bronce','Marco de Bronce',5), ('plata','Marco de Plata',10),
  ('oro','Marco de Oro',15), ('diamante','Marco de Diamante',20);

ALTER TABLE public.profiles
  ADD COLUMN xp_total int NOT NULL DEFAULT 0 CONSTRAINT profiles_xp_total_non_negative CHECK (xp_total >= 0),
  ADD COLUMN equipped_frame text NULL REFERENCES public.collectible_frames(code);

CREATE TABLE public.xp_events (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    application_id uuid NOT NULL UNIQUE,
    mission_id uuid NULL REFERENCES public.missions(id) ON DELETE SET NULL,
    xp int NOT NULL CHECK (xp BETWEEN 60 AND 160),
    xp_before int NOT NULL CHECK (xp_before >= 0),
    xp_after int NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    seen_at timestamptz NULL,
    CONSTRAINT xp_events_after_consistent CHECK (xp_after = xp_before + xp)
);
CREATE INDEX xp_events_user_unseen_idx ON public.xp_events (user_id) WHERE seen_at IS NULL;

ALTER TABLE public.collectible_frames ENABLE ROW LEVEL SECURITY;  -- sin políticas
ALTER TABLE public.xp_events ENABLE ROW LEVEL SECURITY;           -- sin políticas
REVOKE ALL ON public.collectible_frames, public.xp_events FROM PUBLIC, anon, authenticated;
COMMENT ON COLUMN public.profiles.level IS
  'OBSOLETA (HU-081, 2026-12-10): la app no la lee; el nivel se deriva de xp_total con public.level_for_xp. Eliminar en un change coordinado.';
```

`profiles` no recibe grants nuevos: el `GRANT SELECT` de tabla ya cubre las columnas nuevas y el `GRANT UPDATE (nickname, gender, description, avatar_id, photo_url)` es por columna. `$permissions$` falla si `has_column_privilege('authenticated'|'anon', 'public.profiles', 'xp_total'|'equipped_frame', 'UPDATE'|'INSERT')`.

### Funciones (todas `SET search_path = ''`)

| Función | Tipo | EXECUTE |
|---------|------|---------|
| `xp_for_mission(p_modality text, p_duration_seconds bigint) RETURNS int` | `sql IMMUTABLE`: `CASE WHEN p_modality = 'campo' THEN 100 ELSE 60 END + CASE WHEN p_duration_seconds >= 0 THEN LEAST(60, p_duration_seconds / 60) ELSE 0 END` (NULL o negativo ⇒ base) | nadie |
| `level_for_xp(p_xp int) RETURNS int` | `plpgsql IMMUTABLE`, bucle `WHILE p_xp >= 50*(lvl)*(lvl+3) LOOP lvl := lvl+1` (umbral del nivel `lvl+1`) | nadie |
| `award_mission_xp(uuid, boolean) RETURNS int` | `SECURITY DEFINER`. Lee `applications a JOIN missions m LEFT JOIN mission_lifecycle_times t`; duración `floor(extract(epoch FROM completed_at − started_at))` si `completed_at >= started_at`; `FOR UPDATE` del perfil; `INSERT … ON CONFLICT (application_id) DO NOTHING RETURNING`; si no insertó ⇒ 0; `UPDATE profiles SET xp_total`; si `NOT p_retroactive`, inserta una notificación por cada marco con `required_level > level_for_xp(xp_before) AND required_level <= level_for_xp(xp_after)` | nadie |
| `hu081_award_xp_on_verification() RETURNS trigger` | `SECURITY DEFINER`, defensivo (D5); `RETURN NULL` | nadie |
| `get_my_progress() RETURNS TABLE(xp_total int, equipped_frame text, unseen_xp_before int)` | `sql STABLE SECURITY DEFINER`, filtra `auth.uid()`; sin sesión ⇒ 0 filas | `authenticated` |
| `mark_xp_seen(p_up_to_xp int) RETURNS void` | `SECURITY DEFINER` | `authenticated` |
| `equip_frame(p_code text) RETURNS void` / `unequip_frame() RETURNS void` | `SECURITY DEFINER`; sin sesión ⇒ `42501 'Acción no autorizada'`; código desconocido ⇒ `P0001 'Marco no disponible'` | `authenticated` |

Todas: `REVOKE ALL … FROM PUBLIC, anon, authenticated` y `GRANT EXECUTE … TO authenticated` solo en las cuatro RPC.

```sql
CREATE TRIGGER hu081_award_xp_on_verification
AFTER INSERT ON public.mission_participation_verifications
FOR EACH ROW EXECUTE FUNCTION public.hu081_award_xp_on_verification();
-- El trigger se crea ANTES del backfill: su lock se mantiene hasta COMMIT, así ninguna
-- verificación concurrente queda fuera; ON CONFLICT evita dobles.
SELECT public.award_mission_xp(v.application_id, true)
FROM public.mission_participation_verifications AS v ORDER BY v.verified_at, v.application_id;
```

**Notificación** (`user_notifications`, `source_report_id` NULL): `title = '¡Desbloqueaste el ' || f.name || '!'` (p. ej. "¡Desbloqueaste el Marco de Bronce!"); `message = 'Alcanzaste el nivel ' || f.required_level || '. Equípalo desde tu Mochila en Mi perfil.'`.

**03 — columnas del SELECT único**: tablas con RLS y sin políticas; sin privilegios cliente en `xp_events`/`collectible_frames`; columnas nuevas sin UPDATE/INSERT cliente; 4 RPC `prosecdef` + `search_path` + EXECUTE solo `authenticated` (ni `anon` ni `PUBLIC`); funciones internas sin EXECUTE cliente; trigger `AFTER INSERT ROW` habilitado; catálogo = 5 filas exactas; `casos_nivel_ok` (tabla compartida contra `level_for_xp`); `casos_xp_ok` (NULL/0 s/59 s/30 min/3 h × campo/remota ⇒ 100/100/100/130/160 y 60/60/60/90/120); `verificaciones_sin_xp = 0`; `perfiles_descuadrados = 0` (`xp_total ≠ SUM(xp_events.xp)`); `COMMENT` de `profiles.level` presente; `todo_ok`.

### Tabla de casos compartida (SQL `03` y `LevelCalculatorTest`)

| xp_total | nivel | XP en el nivel | XP para el siguiente |
|---|---|---|---|
| 0 | 1 | 0 | 200 |
| 199 | 1 | 199 | 200 |
| 200 | 2 | 0 | 300 |
| 499 | 2 | 299 | 300 |
| 500 | 3 | 0 | 400 |
| 1250 | 4 | 350 | 500 |
| 1399 | 4 | 499 | 500 |
| 1400 | 5 | 0 | 600 |
| 5400 | 10 | 0 | 1100 |
| 11900 | 15 | 0 | 1600 |
| 20900 | 20 | 0 | 2100 |

## Data Flow

### Verificación → XP → marco → notificación

```mermaid
sequenceDiagram
    actor S as Solucionador
    participant App as MissionCompletionVerification (app)
    participant V as RPC verify_mission_participation
    participant MPV as mission_participation_verifications
    participant T as hu081_award_xp_on_verification
    participant A as award_mission_xp
    participant DB as profiles / xp_events / user_notifications
    S->>App: ingresa código CALI-…
    App->>V: rpc(p_mission_id, p_code)
    V->>MPV: INSERT … ON CONFLICT DO NOTHING
    alt fila nueva
        MPV->>T: AFTER INSERT
        T->>A: award_mission_xp(application_id, false)
        A->>DB: SELECT xp_total FOR UPDATE; xp_for_mission(modalidad, duración)
        A->>DB: INSERT xp_events (xp_before, xp_after, seen_at NULL) ON CONFLICT DO NOTHING
        A->>DB: UPDATE profiles.xp_total
        A->>DB: INSERT user_notifications por marco cruzado
        Note over T,A: cualquier error ⇒ RAISE WARNING; la verificación sigue
    else reintento (ya acreditada)
        Note over MPV: sin INSERT ⇒ sin trigger ⇒ sin XP extra
    end
    V-->>App: true
```

### Menú → progreso → animación → visto

```mermaid
sequenceDiagram
    participant Nav as MainMenuDestinationScreen
    participant VM as ProfileSummaryViewModel
    participant UC as GetMyProgressUseCase
    participant R as GamificationRepositoryImpl
    participant DB as RPC get_my_progress / mark_xp_seen
    participant Card as XpLevelCard
    Nav->>VM: refresh() (LaunchedEffect(Unit))
    VM->>UC: invoke()
    UC->>R: getMyProgress()
    R->>DB: rpc("get_my_progress")
    alt ok
        DB-->>R: xp_total=1250, equipped_frame='madera', unseen_xp_before=1100
        VM-->>Nav: progress (StateFlow)
        Nav->>Card: XpLevelCard(xpTotal, animateFrom=1100, onAnimationFinished)
        Card->>Card: Animatable 1100→1250, LevelCalculator por frame
        Card->>VM: onAnimationFinished() → markXpSeen(1250)
        VM->>DB: rpc("mark_xp_seen", p_up_to_xp=1250)
        VM-->>Nav: unseenXpBefore = null (no se repite)
    else error (SQL sin aplicar / red)
        VM-->>Nav: PlayerProgress.EMPTY (Nivel 1, 0 XP, sin marco)
    end
```

### Equipar / desequipar (Mochila)

```mermaid
sequenceDiagram
    actor U as Usuario
    participant B as BackpackScreen
    participant VM as BackpackViewModel
    participant UC as EquipFrameUseCase / UnequipFrameUseCase
    participant R as GamificationRepositoryImpl
    participant DB as RPC equip_frame / unequip_frame
    U->>B: "EQUIPAR" en Marco de Bronce
    B->>VM: equip(BRONZE)
    VM->>UC: invoke(progress, BRONZE)
    alt bloqueado localmente
        UC-->>VM: failure("Este marco aún está bloqueado") sin red
    else
        UC->>R: equipFrame(BRONZE)
        R->>DB: rpc(p_code='bronce')
        alt P0001 bloqueado
            R-->>UC: throw IllegalStateException("Este marco aún está bloqueado")
        else ok
            UC-->>VM: success → equippedFrame = BRONZE, mensaje "Marco equipado"
        end
    end
    U->>B: "DESEQUIPAR"
    B->>VM: unequip() → rpc unequip_frame → equippedFrame = null, "Marco retirado"
```

## Interfaces / Contracts (Kotlin)

```kotlin
enum class CollectibleFrame(val code: String, val displayName: String, val requiredLevel: Int) {
    WOOD("madera", "Marco de Madera", 3), BRONZE("bronce", "Marco de Bronce", 5),
    SILVER("plata", "Marco de Plata", 10), GOLD("oro", "Marco de Oro", 15),
    DIAMOND("diamante", "Marco de Diamante", 20);
    companion object { fun fromCode(code: String?): CollectibleFrame? }
}
data class LevelProgress(val level: Int, val xpIntoLevel: Int, val xpForNextLevel: Int) { val fraction: Float }
object LevelCalculator {                  // puro, espejo de level_for_xp
    fun xpToReachLevel(level: Int): Int   // 50·(L−1)·(L+2)
    fun progressFor(xpTotal: Int): LevelProgress   // xp < 0 ⇒ como 0
}
data class PlayerProgress(val xpTotal: Int, val equippedFrame: CollectibleFrame?, val unseenXpBefore: Int?) {
    val level: LevelProgress; fun isUnlocked(frame: CollectibleFrame): Boolean
    companion object { val EMPTY = PlayerProgress(0, null, null) }
}
data class PublicProgress(val userId: String, val xpTotal: Int, val equippedFrame: CollectibleFrame?)

interface GamificationRepository {
    suspend fun getMyProgress(): PlayerProgress
    suspend fun markXpSeen(upToXp: Int)
    suspend fun equipFrame(frame: CollectibleFrame)
    suspend fun unequipFrame()
    suspend fun getPublicProgress(userIds: List<String>): Map<String, PublicProgress>
}
// Casos de uso (Result<T>): GetMyProgressUseCase, MarkXpSeenUseCase, EquipFrameUseCase(progress, frame)
// (rechaza local si !progress.isUnlocked), UnequipFrameUseCase, GetPublicProgressUseCase(userIds).

@Composable fun FramedAvatar(frame: CollectibleFrame?, size: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit)
@Composable fun XpLevelCard(xpTotal: Int, animateFromXp: Int?, onAnimationFinished: () -> Unit)
```

`GamificationRepositoryImpl` (`data/repository`) usa `supabase.postgrest.rpc(...)` con DTO `@Serializable` (`xp_total`, `equipped_frame`, `unseen_xp_before`); `get_my_progress` sin filas ⇒ `PlayerProgress.EMPTY`; `GamificationErrorMapper` traduce `P0001`/mensajes del RPC a `IllegalStateException` en español ("Este marco aún está bloqueado", "Marco no disponible") y el resto a "No se pudo cargar tu progreso". `getPublicProgress(emptyList())` no hace red.

**Marcos pixel** (`ui/components/FramedAvatar.kt`, paleta `FramePalette(base, light, dark, accent)`): fondo `PixelColors.Edge` tras el contenido, borde exterior negro de 1 `unit`, luz arriba/izquierda y sombra abajo/derecha (como `pixelBlock`).
- Madera `#8B5A2B/#B07A45/#5C3A1A`: vetas oscuras de 1×2 `unit` cada 3 `unit`.
- Bronce `#CD7F32/#E8A867/#8A5220`: remaches claros de 1 `unit` en las 4 esquinas.
- Plata `#C0C7D6/#FFFFFF/#7A8296`: bisel doble.
- Oro `PixelColors.Gold/#FFE08A/#B07F12`: bisel + gema `PixelColors.Redstone` 2×2 en esquinas.
- Diamante `PixelColors.Diamond/#BDE6FF/#2C7BB6`: bisel + destellos blancos estáticos de 1 `unit` (sin animación infinita, evita recomposición).

**Dónde se aplica** (`frame = null` ⇒ dibuja solo el contenido, sin cambio visual):
1. Menú: lambda `avatar` en `AppNavigation.MainMenuDestinationScreen` (`ProfileAvatar` 148 dp).
2. Mi perfil: `ProfileIdentity` en `MyProfileSections.kt` (`PixelAvatarBlock` 112 dp).
3. `PublicProfileSheet`: alrededor de `ProfilePhoto` 96 dp (no del avatar ilustrado).
4. `ui/missions/PublicProfileScreen.kt`: alrededor del `AsyncImage`.
5. `ui/missions/ApplicantCards.kt` `ApplicantAvatar` (48 dp, `unit` = 2 dp).
6. Mochila: vista previa de cada marco sobre el avatar propio.
Excluidos: `InitialProfileScreen`, Editar perfil, `AvatarPicker`, panel en vivo.

## File Changes

| File | Action | Description |
|------|--------|-------------|
| `supabase/changes/2026-12-10_hu081_0{1..4}_*.sql` | Create | Ver sección SQL |
| `domain/model/CollectibleFrame.kt`, `PlayerProgress.kt` (incl. `LevelProgress`, `PublicProgress`) | Create | Modelos |
| `domain/model/LevelCalculator.kt` | Create | Curva pura |
| `domain/repository/GamificationRepository.kt` | Create | Contrato |
| `domain/usecase/GamificationUseCases.kt` | Create | 5 casos de uso |
| `data/repository/GamificationRepositoryImpl.kt`, `GamificationErrorMapper.kt` | Create | RPC + lectura pública |
| `di/GamificationModule.kt`; `MisionesApp.kt` | Create/Modify | Repo, mapper, casos de uso, `BackpackViewModel`; registrar módulo |
| `di/ProfileModule.kt`, `di/RepositoryModule.kt` | Modify | Nuevos parámetros de `ProfileSummaryViewModel`, `MyProfileViewModel`, `PublicProfileViewModel` (ambos) y `ApplicantsViewModel` |
| `domain/model/MissionApplicant.kt`, `ApplicantPublicProfile.kt`; `data/repository/ApplicationRepositoryImpl.kt` | Modify | Quitar `level` (modelo y selects) |
| `ui/components/FramedAvatar.kt`, `ui/components/PixelXpBar.kt` | Create | Marco pixel y barra de 10 bloques reutilizable |
| `ui/navigation/MainMenuScreen.kt` | Modify | `XpLevelCard` parametrizada y animada; nuevo parámetro `xpCard` (o `progress` + callback) en `MainMenuScreen` |
| `ui/navigation/AppNavigation.kt` | Modify | `MainMenuDestinationScreen` pasa progreso/`markXpSeen` y envuelve avatar; `COLLECTIONS → ProfileFlowDestination.Backpack(false)`; callbacks de Mochila en `ProfileFlowRoute` |
| `ui/navigation/ProfileNavigation.kt` | Modify | `Backpack(fromProfile)`, `onOpenBackpack`, `onBackpackBack(fromProfile)` |
| `ui/profile/ProfileSummaryViewModel.kt` | Modify | `progress: PlayerProgress = EMPTY`, `markXpSeen(upTo)` |
| `ui/profile/me/MyProfileViewModel.kt`, `MyProfileSections.kt`, `MyProfileScreen.kt` | Modify | Quita `LEVEL_LABEL`; "Nivel 4 - 350 / 500 XP" + `PixelXpBar`; botón "MOCHILA" (`PixelColors.Grass`); `FramedAvatar` |
| `ui/profile/backpack/BackpackScreen.kt`, `BackpackViewModel.kt` | Create | Mochila pixel: 5 tarjetas `PixelPanel`, bloqueadas con "Se desbloquea en el nivel N", botones EQUIPAR/DESEQUIPAR, `PixelDialog` de error |
| `ui/profile/publicprofile/*`, `ui/missions/PublicProfileViewModel.kt`, `PublicProfileScreen.kt`, `ApplicantsViewModel.kt`, `ApplicantCards.kt` | Modify | Nivel real vía `GetPublicProgressUseCase` (fallo ⇒ nivel 1) y `FramedAvatar` |

## Testing Strategy (strict TDD, JUnit 4 + MockK + coroutines-test)

| Capa | Qué | Cómo |
|------|-----|------|
| Dominio | `LevelCalculatorTest` (tabla compartida + xp negativo), `CollectibleFrameTest` (`fromCode` válido/nulo/desconocido, niveles), `PlayerProgressTest` (`isUnlocked` en 2/3/5/20, `EMPTY`) | Puro, parametrizado por filas |
| Casos de uso | `GamificationUseCasesTest`: `Result` éxito/fallo; `EquipFrameUseCase` bloqueado no llama al repo; `GetPublicProgressUseCase` con lista vacía | MockK `coEvery`/`coVerify(exactly = 0)` |
| Data | `GamificationErrorMapperTest` (P0001, 42501, función inexistente, red) | Como `ProfileErrorMapperTest` |
| ViewModels | `ProfileSummaryViewModelTest` (progreso, fallback EMPTY, `markXpSeen(xpTotal)` limpia `unseenXpBefore` y falla en silencio), `MyProfileViewModelTest` (reemplaza `levelIsAlwaysLevelOne` por `levelComesFromProgress` y `levelFallsBackToOneWhenProgressFails`), `BackpackViewModelTest` (carga, equipar, desequipar, bloqueado, error), `ApplicantsViewModelTest`/`PublicProfileViewModelTest` (mapa de progreso y fallback) | `MainDispatcherRule` |
| SQL | `03` (casos de nivel y XP, permisos, trigger, reconciliación) | Tech lead ejecuta y comparte `todo_ok` |
| Manual | Gherkin HU-081..086 en dispositivo; verificar dos veces la misma participación | Emulador |

## Migration / Rollout

1. Tech lead: `01` → `02` → `03` (`todo_ok = true`) en la BD compartida. **SQL antes que la app.**
2. Merge de la app (un commit por HU). Si el SQL no está aplicado: `get_my_progress` falla ⇒ `EMPTY`; `getPublicProgress` falla ⇒ mapa vacío; la Mochila muestra error con "REINTENTAR"; nada más cambia porque ningún select existente pide columnas nuevas.
3. Rollback BD: `04` (o solo `DROP TRIGGER` para detener el otorgamiento conservando XP). Rollback app: revertir commits en orden inverso; tras `04` la app vuelve a comportarse como en el paso 2.

## Risks

| Riesgo | Mitigación |
|--------|-----------|
| Trigger silencia errores y se pierde XP | `RAISE WARNING` en logs + `verificaciones_sin_xp` en `03`; reconciliar re-ejecutando `SELECT award_mission_xp(id, true)` sobre las faltantes |
| Trigger existente en `profiles` (p. ej. derivación de `full_name`) reacciona al `UPDATE xp_total` | `01` lista los triggers; `award_mission_xp` actualiza solo `xp_total` |
| Grants por defecto de Supabase en tablas/funciones nuevas | `REVOKE` explícito + `$permissions$` aborta la migración |
| Conflictos en archivos de compañeros (`ApplicantCards`, `PublicProfileScreen`, `ApplicantsViewModel`, `ApplicationRepositoryImpl`) | Cambios aditivos con parámetros por defecto; avisar antes del PR |
| `schema.sql` desfasado | No se edita (proposal); deuda anotada |

## Open Questions

- Ninguna bloqueante. Confirmar con el tech lead si `profiles` tiene triggers `BEFORE UPDATE` no versionados (lo revela `01`).
