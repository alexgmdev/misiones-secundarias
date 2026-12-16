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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MissionFilterBoundaryTest {
    private val filter = FilterMissionsUseCase()
    private val today = LocalDate.of(2026, 1, 5)
    private val mission =
        Mission(
            id = "m",
            publisherId = "p",
            title = "Taller",
            description = "Música",
            modality = "campo",
            maxParticipants = 3,
            status = "Publicada",
        )

    @Test
    fun chipsRemoveOnlyOneCriterionAndRespectPersonalList() {
        val filters =
            MissionFilters(
                query = "taller",
                sort = MissionSort.CERCANAS,
                modality = ModalityFilter.CAMPO,
                maxDistanceKm = 2,
                date = DateWindow.HOY,
                categories = setOf("Arte", "Aire libre"),
                reward = RewardFilter.SIN_PREMIO,
                teamSize = TeamSizeFilter.DOS_A_TRES,
                status = "Publicada",
            )
        val chips = filters.activeFilters()
        assertEquals(8, chips.size)
        chips.forEach {
            assertEquals(7, it.without.activeFilters().size)
            assertEquals("taller", it.without.query)
        }
        assertTrue(filters.cleared().activeFilters().isEmpty())
        assertEquals("taller", filters.cleared().query)
        assertFalse(filters.cleared().needsLocation)
        assertTrue(filters.needsLocation)
        assertTrue(filters.copy(maxDistanceKm = null).needsLocation)
        assertFalse(filters.effectiveFor(true).needsLocation)
        assertNull(filters.effectiveFor(false).status)
        assertEquals(MissionSort.RECIENTES, filters.copy(sort = MissionSort.RECIENTES).effectiveFor(true).sort)
    }

    @Test
    fun weekendExcludesOldNextWeekAndUnscheduledMissions() {
        val dates = listOf("04", "05", "10", "11", "12", "17")
        val scheduled = dates.map { day -> mission.copy(id = day, dateTime = "2026-01-${day}T12:00:00Z") }
        val items = scheduled + mission + mission.copy(id = "invalid", dateTime = "invalid")
        val result = filter(items, MissionFilters(date = DateWindow.FIN_DE_SEMANA), null, today)
        assertEquals(listOf("10", "11"), result.map { it.mission.id })
    }

    @Test
    fun caseInsensitiveFiltersSkipMissingOrDistantLocations() {
        val near = mission.copy(location = "POINT(-76.5 3.4)", category = " Arte ")
        val far = near.copy(id = "other", location = "POINT(-75 4)")
        val items = listOf(mission, near, far, near.copy(id = "missing", location = null))
        val filters = MissionFilters(maxDistanceKm = 1, categories = setOf("arte"), status = "publicada", query = " música ")
        val result = filter(items, filters, GeoPoint(3.4, -76.5), today)
        assertEquals(near, result.single().mission)
        assertEquals(3, filter(items, filters, null, today).size)
    }

    @Test
    fun pastMissionsAreOrderedMostRecentFirst() {
        val older = mission.copy(id = "1", dateTime = "2025-01-01T13:00:00Z")
        val newer = mission.copy(id = "2", dateTime = "2025-02-01T13:00:00Z")
        val result = filter(listOf(older, newer), MissionFilters(), null, today)
        assertEquals(listOf("2", "1"), result.map { it.mission.id })
    }
}
