package com.groovycow.misionessecundarias.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MissionFiltersTest {
    @Test
    fun defaultFiltersHaveNoActiveChips() {
        assertEquals(emptyList<String>(), MissionFilters().activeFilters().map { it.label })
    }

    @Test
    fun eachCriterionIsListedAndCanBeRemovedAlone() {
        val filters =
            MissionFilters(
                modality = ModalityFilter.CAMPO,
                maxDistanceKm = 5,
                categories = setOf("Hogar", "Social"),
            )

        val chips = filters.activeFilters()

        assertEquals(listOf("Campo", "Hasta 5 km", "Hogar", "Social"), chips.map { it.label })
        assertEquals(setOf("Social"), chips[2].without.categories)
        assertEquals(null, chips[1].without.maxDistanceKm)
    }

    @Test
    fun clearingKeepsTheSearchText() {
        val filters = MissionFilters(query = "perro", reward = RewardFilter.CON_PREMIO, sort = MissionSort.RECIENTES)

        assertEquals(MissionFilters(query = "perro"), filters.cleared())
    }

    @Test
    fun myMissionsIgnoreDistanceAndAvailableOnesIgnoreStatus() {
        val filters = MissionFilters(maxDistanceKm = 2, sort = MissionSort.CERCANAS, status = "Borrador")

        assertEquals(MissionFilters(status = "Borrador"), filters.effectiveFor(onlyMine = true))
        assertEquals(filters.copy(status = null), filters.effectiveFor(onlyMine = false))
    }
}
