package com.groovycow.misionessecundarias.ui.missions

import com.groovycow.misionessecundarias.data.repository.forOfflineList
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.PublisherProfile
import com.groovycow.misionessecundarias.domain.repository.CachedMissionCatalog
import com.groovycow.misionessecundarias.domain.repository.OfflineMissionCatalog
import com.groovycow.misionessecundarias.domain.usecase.GetMyMissionsUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class OfflineMissionsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val catalog = mockk<OfflineMissionCatalog>()
    private val ownMissions = mockk<GetMyMissionsUseCase>()
    private val mission =
        Mission(
            id = "m1",
            publisherId = "publisher",
            title = "Sembrar",
            description = "Datos de la misión",
            requirements = "Guantes",
            location = "POINT(-76.5 3.4)",
            meetingPoint = "Punto exacto",
            publisherProfile = PublisherProfile("Publicador"),
            modality = "campo",
            maxParticipants = 2,
            status = "Publicada",
        )
    private val snapshot = CachedMissionCatalog(listOf(mission.forOfflineList()), 123L)

    @Test
    fun networkFailureShowsOnlyTheCachedSummaryAndUpdatesWhenSynced() {
        val stored = MutableStateFlow<CachedMissionCatalog?>(snapshot)
        coEvery { catalog.refresh() } returns Result.failure(IOException("offline"))
        every { catalog.observe() } returns stored

        val model = newViewModel()

        assertEquals(snapshot.missions, model.uiState.value.missions)
        assertEquals(123L, model.uiState.value.cachedAtMillis)
        stored.value = CachedMissionCatalog(emptyList(), 456L)
        assertEquals(emptyList<Mission>(), model.uiState.value.missions)
        assertEquals(456L, model.uiState.value.cachedAtMillis)
    }

    @Test
    fun nonNetworkFailureNeverUsesCachedData() {
        coEvery { catalog.refresh() } returns Result.failure(IllegalStateException("sin autorización"))

        val model = newViewModel()

        assertNotNull(model.uiState.value.error)
        assertNull(model.uiState.value.cachedAtMillis)
        verify(exactly = 0) { catalog.observe() }
    }

    @Test
    fun switchingToOwnMissionsClearsCachedStateAndStopsItsUpdates() {
        val stored = MutableStateFlow<CachedMissionCatalog?>(snapshot)
        coEvery { catalog.refresh() } returns Result.failure(IOException("offline"))
        every { catalog.observe() } returns stored
        coEvery { ownMissions() } returns Result.success(listOf(mission.copy(id = "own")))
        val model = newViewModel()

        model.loadMyMissions()
        stored.value = CachedMissionCatalog(emptyList(), 456L)

        assertNull(model.uiState.value.cachedAtMillis)
        assertEquals("own", model.uiState.value.missions.single().id)
    }

    @Test
    fun offlineSummaryOmitsPreciseLocationAndDetailData() {
        val summary = mission.forOfflineList()

        assertEquals(mission.title, summary.title)
        assertEquals("", summary.description)
        assertNull(summary.requirements)
        assertNull(summary.location)
        assertNull(summary.meetingPoint)
        assertNull(summary.publisherProfile)
    }

    private fun newViewModel() = MissionViewModel(mockk(), ownMissions, offlineCatalog = catalog)
}
