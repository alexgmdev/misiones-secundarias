package com.groovycow.misionessecundarias.ui.missions

import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionFilters
import com.groovycow.misionessecundarias.domain.usecase.GetMissionsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyMissionsUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Pruebas de la lista de misiones y del filtro "Mis misiones". */
class MissionViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val getMissions = mockk<GetMissionsUseCase>()
    private val getMyMissions = mockk<GetMyMissionsUseCase>()
    private val published = listOf(mission("p1", "Publicada"), mission("p2", "Publicada"))
    private val mine = listOf(mission("m1", "Borrador"), mission("m2", "En progreso"))

    @Test
    fun loadMissionsShowsPublishedMissions() {
        coEvery { getMissions() } returns Result.success(published)

        val viewModel = MissionViewModel(getMissions, getMyMissions)

        assertEquals(published, viewModel.uiState.value.missions)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun loadMyMissionsReplacesListWithOwnMissions() {
        coEvery { getMissions() } returns Result.success(published)
        coEvery { getMyMissions() } returns Result.success(mine)
        val viewModel = MissionViewModel(getMissions, getMyMissions)

        viewModel.loadMyMissions()

        assertEquals(mine, viewModel.uiState.value.missions)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun switchingBackToAllShowsPublishedMissionsAgain() {
        coEvery { getMissions() } returns Result.success(published)
        coEvery { getMyMissions() } returns Result.success(mine)
        val viewModel = MissionViewModel(getMissions, getMyMissions)
        viewModel.loadMyMissions()

        viewModel.loadMissions()

        assertEquals(published, viewModel.uiState.value.missions)
    }

    @Test
    fun loadMyMissionsFailureShowsErrorAndNoMissions() {
        coEvery { getMissions() } returns Result.success(published)
        coEvery { getMyMissions() } returns Result.failure(IllegalStateException("sin sesión"))
        val viewModel = MissionViewModel(getMissions, getMyMissions)

        viewModel.loadMyMissions()

        assertNotNull(viewModel.uiState.value.error)
        assertEquals(emptyList<Mission>(), viewModel.uiState.value.missions)
    }

    @Test
    fun changingFiltersUpdatesTheResults() {
        coEvery { getMissions() } returns Result.success(published)
        val viewModel = MissionViewModel(getMissions, getMyMissions)

        viewModel.onFiltersChange(MissionFilters(query = "p2"))

        assertEquals(listOf("p2"), viewModel.uiState.value.results.map { it.mission.id })
    }

    @Test
    fun filtersSurviveReloadingAndSwitchingTabs() {
        coEvery { getMissions() } returns Result.success(published)
        coEvery { getMyMissions() } returns Result.success(mine)
        val viewModel = MissionViewModel(getMissions, getMyMissions)
        viewModel.onFiltersChange(MissionFilters(query = "m2"))

        viewModel.loadMyMissions()

        assertTrue(viewModel.uiState.value.showOnlyMine)
        assertEquals(listOf("m2"), viewModel.uiState.value.results.map { it.mission.id })
    }

    @Test
    fun categoriesComeFromTheLoadedMissionsWithoutRepeating() {
        val withCategories =
            listOf(
                mission("a", "Publicada").copy(category = "Hogar"),
                mission("b", "Publicada").copy(category = " Hogar "),
                mission("c", "Publicada").copy(category = ""),
            )
        coEvery { getMissions() } returns Result.success(withCategories)

        val viewModel = MissionViewModel(getMissions, getMyMissions)

        assertEquals(listOf("Hogar"), viewModel.uiState.value.categories)
    }

    @Test
    fun aReplacedLoadNeverShowsItsCancellationAsAnError() {
        // Los casos de uso pueden convertir la cancelación en un Result fallido.
        val lateAnswer = CompletableDeferred<Unit>()
        coEvery { getMissions() } coAnswers {
            try {
                awaitCancellation()
            } catch (e: CancellationException) {
                // Igual que en el dispositivo: la respuesta llega después de iniciar la otra carga.
                withContext(NonCancellable) { lateAnswer.await() }
                Result.failure(e)
            }
        }
        coEvery { getMyMissions() } returns Result.success(mine)
        val viewModel = MissionViewModel(getMissions, getMyMissions)

        viewModel.loadMyMissions()
        lateAnswer.complete(Unit)

        assertNull(viewModel.uiState.value.error)
        assertEquals(mine, viewModel.uiState.value.missions)
    }

    private fun mission(
        id: String,
        status: String,
    ) = Mission(
        id = id,
        publisherId = "publisher-1",
        title = "Misión $id",
        description = "Descripción",
        modality = "campo",
        dateTime = "2026-11-20T14:00:00Z",
        maxParticipants = 5,
        status = status,
    )
}
