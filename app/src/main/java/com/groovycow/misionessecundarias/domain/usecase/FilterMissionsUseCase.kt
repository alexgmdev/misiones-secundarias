package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.DateWindow
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionFilters
import com.groovycow.misionessecundarias.domain.model.MissionSort
import com.groovycow.misionessecundarias.domain.model.RewardFilter
import com.groovycow.misionessecundarias.domain.util.GeoPoint
import com.groovycow.misionessecundarias.domain.util.GeoUtils
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

/** Misión visible junto con su distancia aproximada al usuario, si se conoce. */
data class MissionResult(
    val mission: Mission,
    val distanceKm: Double?,
)

/** Filtra y ordena las misiones de la vista "Ver misiones". */
class FilterMissionsUseCase {
    /**
     * @param missions Misiones cargadas.
     * @param filters Criterios elegidos.
     * @param userLocation Ubicación del usuario; sin ella la distancia no oculta misiones.
     * @param today Fecha actual en Cali.
     */
    operator fun invoke(
        missions: List<Mission>,
        filters: MissionFilters,
        userLocation: GeoPoint?,
        today: LocalDate,
    ): List<MissionResult> =
        missions
            .map { MissionResult(it, distanceTo(it, userLocation)) }
            .filter { matches(it, filters, userLocation, today) }
            .sortedWith(comparatorFor(filters.sort, today))

    private fun matches(
        result: MissionResult,
        filters: MissionFilters,
        userLocation: GeoPoint?,
        today: LocalDate,
    ): Boolean {
        val mission = result.mission
        return listOf(
            matchesQuery(mission, filters.query),
            filters.modality.databaseValue?.equals(mission.modality, ignoreCase = true) ?: true,
            matchesCategory(mission, filters.categories),
            matchesDistance(result.distanceKm, filters.maxDistanceKm, userLocation),
            matchesDate(mission, filters.date, today),
            matchesReward(mission, filters.reward),
            mission.maxParticipants in filters.teamSize.range,
            filters.status?.equals(mission.status, ignoreCase = true) ?: true,
        ).all { it }
    }

    private fun matchesQuery(
        mission: Mission,
        query: String,
    ) = query.isBlank() ||
        mission.title.contains(query.trim(), ignoreCase = true) ||
        mission.description.contains(query.trim(), ignoreCase = true)

    private fun matchesCategory(
        mission: Mission,
        categories: Set<String>,
    ) = categories.isEmpty() || categories.any { it.equals(mission.category?.trim(), ignoreCase = true) }

    private fun matchesDistance(
        distanceKm: Double?,
        maxDistanceKm: Int?,
        userLocation: GeoPoint?,
    ) = maxDistanceKm == null || userLocation == null || (distanceKm != null && distanceKm <= maxDistanceKm)

    private fun matchesDate(
        mission: Mission,
        window: DateWindow,
        today: LocalDate,
    ): Boolean {
        val day = localDay(mission.dateTime)
        val thisWeek = day != null && !day.isBefore(today) && day.isBefore(today.plusDays(DAYS_IN_WEEK))
        return when (window) {
            DateWindow.CUALQUIERA -> true
            DateWindow.HOY -> day == today
            DateWindow.ESTA_SEMANA -> thisWeek
            DateWindow.FIN_DE_SEMANA -> thisWeek && day?.dayOfWeek in WEEKEND
            DateWindow.POR_ACORDAR -> mission.dateTime == null
        }
    }

    private fun matchesReward(
        mission: Mission,
        filter: RewardFilter,
    ) = when (filter) {
        RewardFilter.TODAS -> true
        RewardFilter.CON_PREMIO -> !mission.reward.isNullOrBlank()
        RewardFilter.SIN_PREMIO -> mission.reward.isNullOrBlank()
    }

    private fun comparatorFor(
        sort: MissionSort,
        today: LocalDate,
    ): Comparator<MissionResult> =
        when (sort) {
            // Primero las que están por venir, luego las que no tienen fecha y al final las pasadas.
            MissionSort.PROXIMAS ->
                compareBy<MissionResult> { dateGroup(it.mission, today) }
                    .thenBy {
                        val instant = instantOf(it.mission.dateTime)
                        // Entre las pasadas va primero la más reciente.
                        if (dateGroup(it.mission, today) == PAST) -instant else instant
                    }
            MissionSort.CERCANAS -> compareBy { it.distanceKm ?: Double.MAX_VALUE }
            MissionSort.RECIENTES -> compareByDescending { instantOf(it.mission.createdAt) }
        }

    private fun dateGroup(
        mission: Mission,
        today: LocalDate,
    ): Int {
        val day = localDay(mission.dateTime) ?: return UNDATED
        return if (day.isBefore(today)) PAST else UPCOMING
    }

    private fun distanceTo(
        mission: Mission,
        userLocation: GeoPoint?,
    ): Double? {
        val point = GeoUtils.parseWktPoint(mission.location)
        return if (userLocation == null || point == null) {
            null
        } else {
            GeoUtils.calculateDistanceInKm(userLocation.latitude, userLocation.longitude, point.latitude, point.longitude)
        }
    }

    private fun parse(dateTime: String?): OffsetDateTime? = dateTime?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() }

    private fun instantOf(dateTime: String?): Long = parse(dateTime)?.toEpochSecond() ?: 0L

    private fun localDay(dateTime: String?): LocalDate? = parse(dateTime)?.atZoneSameInstant(CALI_ZONE)?.toLocalDate()

    companion object {
        /** Zona horaria con la que se interpretan las fechas. */
        val CALI_ZONE: ZoneId = ZoneId.of("America/Bogota")

        private const val DAYS_IN_WEEK = 7L
        private const val UPCOMING = 0
        private const val UNDATED = 1
        private const val PAST = 2
        private val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    }
}
