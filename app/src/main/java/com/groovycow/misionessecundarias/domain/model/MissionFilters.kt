package com.groovycow.misionessecundarias.domain.model

/** Orden de la lista de misiones. */
enum class MissionSort(val label: String) {
    PROXIMAS("Más próximas"),
    CERCANAS("Más cercanas"),
    RECIENTES("Más recientes"),
}

/** Modalidad buscada; [databaseValue] es `null` cuando no se filtra. */
enum class ModalityFilter(
    val label: String,
    val databaseValue: String?,
) {
    TODAS("Todas", null),
    CAMPO("Campo", "campo"),
    REMOTA("Remota", "remota"),
}

/** Ventana de fechas, calculada con el calendario de Cali. */
enum class DateWindow(val label: String) {
    CUALQUIERA("Cualquier fecha"),
    HOY("Hoy"),
    ESTA_SEMANA("Esta semana"),
    FIN_DE_SEMANA("Fin de semana"),
    POR_ACORDAR("Por acordar"),
}

/** Presencia de recompensa. */
enum class RewardFilter(val label: String) {
    TODAS("Todas"),
    CON_PREMIO("Con premio"),
    SIN_PREMIO("Sin premio"),
}

/** Cantidad total de personas que busca la misión. */
enum class TeamSizeFilter(
    val label: String,
    val range: IntRange,
) {
    CUALQUIERA("Cualquiera", 0..Int.MAX_VALUE),
    UNO("1 persona", 0..1),
    DOS_A_TRES("2 a 3", 2..3),
    CUATRO_O_MAS("4 o más", 4..Int.MAX_VALUE),
}

/** Un criterio aplicado, con los filtros que quedan al quitarlo. */
data class ActiveFilter(
    val label: String,
    val without: MissionFilters,
)

/**
 * Criterios con los que se filtra y ordena la vista de misiones.
 *
 * @property maxDistanceKm Radio máximo, o `null` sin límite.
 * @property categories Categorías aceptadas; vacío acepta todas.
 * @property status Estado buscado en "Mis misiones", o `null` para todos.
 */
data class MissionFilters(
    val query: String = "",
    val sort: MissionSort = MissionSort.PROXIMAS,
    val modality: ModalityFilter = ModalityFilter.TODAS,
    val maxDistanceKm: Int? = null,
    val date: DateWindow = DateWindow.CUALQUIERA,
    val categories: Set<String> = emptySet(),
    val reward: RewardFilter = RewardFilter.TODAS,
    val teamSize: TeamSizeFilter = TeamSizeFilter.CUALQUIERA,
    val status: String? = null,
) {
    /** `true` cuando algún criterio necesita la ubicación del usuario. */
    val needsLocation: Boolean
        get() = maxDistanceKm != null || sort == MissionSort.CERCANAS

    /** Criterios aplicados, sin contar la búsqueda ni el orden. */
    fun activeFilters(): List<ActiveFilter> =
        buildList {
            if (modality != ModalityFilter.TODAS) add(ActiveFilter(modality.label, copy(modality = ModalityFilter.TODAS)))
            maxDistanceKm?.let { add(ActiveFilter("Hasta $it km", copy(maxDistanceKm = null))) }
            if (date != DateWindow.CUALQUIERA) add(ActiveFilter(date.label, copy(date = DateWindow.CUALQUIERA)))
            categories.forEach { add(ActiveFilter(it, copy(categories = categories - it))) }
            if (reward != RewardFilter.TODAS) add(ActiveFilter(reward.label, copy(reward = RewardFilter.TODAS)))
            if (teamSize != TeamSizeFilter.CUALQUIERA) {
                add(ActiveFilter(teamSize.label, copy(teamSize = TeamSizeFilter.CUALQUIERA)))
            }
            status?.let { add(ActiveFilter(it, copy(status = null))) }
        }

    /** Quita todos los criterios y el orden, conservando el texto buscado. */
    fun cleared(): MissionFilters = MissionFilters(query = query)

    /** Descarta los criterios que no aplican en la pestaña indicada. */
    fun effectiveFor(onlyMine: Boolean): MissionFilters =
        if (onlyMine) {
            copy(maxDistanceKm = null, sort = if (sort == MissionSort.CERCANAS) MissionSort.PROXIMAS else sort)
        } else {
            copy(status = null)
        }
}
