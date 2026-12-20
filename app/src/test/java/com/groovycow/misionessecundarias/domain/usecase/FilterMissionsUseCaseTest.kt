package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.DateWindow
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionFilters
import com.groovycow.misionessecundarias.domain.model.MissionSort
import com.groovycow.misionessecundarias.domain.model.ModalityFilter
import com.groovycow.misionessecundarias.domain.model.RewardFilter
import com.groovycow.misionessecundarias.domain.model.TeamSizeFilter
import com.groovycow.misionessecundarias.domain.util.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class FilterMissionsUseCaseTest {
    private val useCase = FilterMissionsUseCase()

    /** Jueves 3 de diciembre de 2026. */
    private val today = LocalDate.of(2026, 12, 3)
    private val user = GeoPoint(3.45, -76.53)

    private val park =
        mission(
            "park",
            title = "Limpieza de parque",
            description = "Recoger basura",
            category = "Ecología",
            people = 5,
            date = "2026-12-05T15:00:00Z",
            location = "POINT(-76.53 3.45)",
            created = "2026-11-01T10:00:00Z",
        )
    private val logo =
        mission(
            "logo",
            title = "Diseño de logo",
            description = "Crear imagen corporativa",
            modality = "remota",
            category = "Diseño",
            people = 1,
            date = null,
            reward = "Un almuerzo",
            created = "2026-11-03T10:00:00Z",
        )
    private val market =
        mission(
            "market",
            title = "Ayuda con mercado",
            description = "Llevar bolsas pesadas",
            category = "Social",
            people = 2,
            date = "2026-12-03T21:00:00Z",
            location = "POINT(-76.54 3.46)",
            created = "2026-11-02T10:00:00Z",
        )
    private val old =
        mission(
            "old",
            title = "Mudanza",
            category = "Social",
            people = 3,
            date = "2026-11-20T15:00:00Z",
            location = "POINT(-76.60 3.50)",
            status = "Completada",
            created = "2026-10-01T10:00:00Z",
        )
    private val missions = listOf(park, logo, market, old)

    @Test
    fun `search matches title or description`() {
        assertEquals(listOf("park"), ids(MissionFilters(query = "parque")))
        assertEquals(listOf("market"), ids(MissionFilters(query = "BOLSAS")))
    }

    @Test
    fun `modality keeps only the chosen one`() {
        assertEquals(listOf("logo"), ids(MissionFilters(modality = ModalityFilter.REMOTA)))
    }

    @Test
    fun `several categories keep missions of any of them`() {
        assertEquals(
            listOf("market", "logo", "old"),
            ids(MissionFilters(categories = setOf("social", "Diseño"))),
        )
    }

    @Test
    fun `date windows use the calendar of Cali`() {
        assertEquals(listOf("market"), ids(MissionFilters(date = DateWindow.HOY)))
        assertEquals(listOf("market", "park"), ids(MissionFilters(date = DateWindow.ESTA_SEMANA)))
        assertEquals(listOf("park"), ids(MissionFilters(date = DateWindow.FIN_DE_SEMANA)))
        assertEquals(listOf("logo"), ids(MissionFilters(date = DateWindow.POR_ACORDAR)))
    }

    @Test
    fun `late night in utc still belongs to the same day in Cali`() {
        val night = mission("night", date = "2026-12-04T03:00:00Z")

        val result = useCase(listOf(night), MissionFilters(date = DateWindow.HOY), null, today)

        assertEquals(listOf("night"), result.map { it.mission.id })
    }

    @Test
    fun `reward filter separates missions with and without reward`() {
        assertEquals(listOf("logo"), ids(MissionFilters(reward = RewardFilter.CON_PREMIO)))
        assertEquals(listOf("market", "park", "old"), ids(MissionFilters(reward = RewardFilter.SIN_PREMIO)))
    }

    @Test
    fun `team size filters by the number of people wanted`() {
        assertEquals(listOf("logo"), ids(MissionFilters(teamSize = TeamSizeFilter.UNO)))
        assertEquals(listOf("market", "old"), ids(MissionFilters(teamSize = TeamSizeFilter.DOS_A_TRES)))
        assertEquals(listOf("park"), ids(MissionFilters(teamSize = TeamSizeFilter.CUATRO_O_MAS)))
    }

    @Test
    fun `status filter keeps only that status`() {
        assertEquals(listOf("old"), ids(MissionFilters(status = "Completada")))
    }

    @Test
    fun `distance keeps field missions within the radius`() {
        assertEquals(listOf("market", "park"), ids(MissionFilters(maxDistanceKm = 2), user))
    }

    @Test
    fun `distance does not hide missions while the location is unknown`() {
        val result = useCase(missions, MissionFilters(maxDistanceKm = 2), null, today)

        assertEquals(4, result.size)
        assertNull(result.first().distanceKm)
    }

    @Test
    fun `upcoming order puts undated and then past missions at the end`() {
        assertEquals(listOf("market", "park", "logo", "old"), ids(MissionFilters(sort = MissionSort.PROXIMAS)))
    }

    @Test
    fun `past missions are listed from the most recent one`() {
        val older = mission("older", date = "2026-11-01T15:00:00Z")

        val result = useCase(listOf(older, old), MissionFilters(), null, today)

        assertEquals(listOf("old", "older"), result.map { it.mission.id })
    }

    @Test
    fun `nearest order leaves missions without distance at the end`() {
        assertEquals(listOf("park", "market", "old", "logo"), ids(MissionFilters(sort = MissionSort.CERCANAS), user))
    }

    @Test
    fun `recent order starts with the newest mission`() {
        assertEquals(listOf("logo", "market", "park", "old"), ids(MissionFilters(sort = MissionSort.RECIENTES)))
    }

    @Test
    fun `filters are combined`() {
        val filters = MissionFilters(categories = setOf("Social"), date = DateWindow.ESTA_SEMANA, query = "ayuda")

        assertEquals(listOf("market"), ids(filters))
    }

    private fun ids(
        filters: MissionFilters,
        location: GeoPoint? = null,
    ) = useCase(missions, filters, location, today).map { it.mission.id }

    private fun mission(
        id: String,
        title: String = id,
        description: String = "Descripción",
        modality: String = "campo",
        category: String? = null,
        people: Int = 2,
        date: String? = null,
        location: String? = null,
        reward: String? = null,
        status: String = "Publicada",
        created: String? = null,
    ) = Mission(
        id = id,
        publisherId = "p",
        title = title,
        description = description,
        modality = modality,
        category = category,
        maxParticipants = people,
        dateTime = date,
        location = location,
        reward = reward,
        status = status,
        createdAt = created,
    )
}
