package com.groovycow.misionessecundarias.ui.profile.history

import com.groovycow.misionessecundarias.domain.model.HistoryRole
import com.groovycow.misionessecundarias.domain.model.MissionHistoryEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryFilterTest {
    private val published = entry("1", HistoryRole.PUBLISHER)
    private val published2 = entry("2", HistoryRole.PUBLISHER)
    private val helped = entry("3", HistoryRole.SOLVER)
    private val all = listOf(published, helped, published2)

    private fun entry(
        id: String,
        role: HistoryRole,
    ) = MissionHistoryEntry(id, "Misión $id", null, "Completada", role)

    @Test
    fun `ALL returns every entry in order`() {
        assertEquals(all, all.filteredBy(HistoryFilter.ALL))
    }

    @Test
    fun `PUBLISHED keeps only publisher entries`() {
        assertEquals(listOf(published, published2), all.filteredBy(HistoryFilter.PUBLISHED))
    }

    @Test
    fun `HELPED keeps only solver entries`() {
        assertEquals(listOf(helped), all.filteredBy(HistoryFilter.HELPED))
    }

    @Test
    fun `countFor matches filtered size`() {
        assertEquals(3, all.countFor(HistoryFilter.ALL))
        assertEquals(2, all.countFor(HistoryFilter.PUBLISHED))
        assertEquals(1, all.countFor(HistoryFilter.HELPED))
        assertEquals(0, emptyList<MissionHistoryEntry>().countFor(HistoryFilter.HELPED))
    }

    @Test
    fun `labels are the tab titles`() {
        assertEquals(listOf("TODAS", "PUBLIQUÉ", "AYUDÉ"), HistoryFilter.entries.map { it.label })
    }
}
