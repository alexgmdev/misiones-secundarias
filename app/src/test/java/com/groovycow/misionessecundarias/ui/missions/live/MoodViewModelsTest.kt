package com.groovycow.misionessecundarias.ui.missions.live

import com.groovycow.misionessecundarias.domain.model.SolverMood
import com.groovycow.misionessecundarias.domain.repository.MoodRepository
import com.groovycow.misionessecundarias.domain.usecase.GetMissionMoodsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyMoodUseCase
import com.groovycow.misionessecundarias.domain.usecase.SetMyMoodUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** Pruebas de HU-057: botón del solucionador y alertas del publicador. */
class MoodViewModelsTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<MoodRepository>()

    private fun solver(saved: Boolean?): SolverMoodViewModel {
        coEvery { repository.getMyMood("m1") } returns saved
        return SolverMoodViewModel(GetMyMoodUseCase(repository), SetMyMoodUseCase(repository))
            .also { it.load("m1") }
    }

    @Test
    fun loadShowsTheSavedMood() {
        assertEquals(false, solver(saved = false).uiState.value["m1"]?.isSatisfied)
    }

    @Test
    fun togglingSendsDissatisfaction() {
        val viewModel = solver(saved = null)
        coEvery { repository.setMyMood("m1", false) } returns Unit

        viewModel.toggle("m1")

        assertEquals(false, viewModel.uiState.value["m1"]?.isSatisfied)
        assertNull(viewModel.uiState.value["m1"]?.error)
        coVerify(exactly = 1) { repository.setMyMood("m1", false) }
    }

    @Test
    fun failedSaveKeepsThePreviousMoodAndShowsAnError() {
        val viewModel = solver(saved = true)
        coEvery { repository.setMyMood("m1", false) } throws IllegalStateException("sin red")

        viewModel.toggle("m1")

        assertEquals(true, viewModel.uiState.value["m1"]?.isSatisfied)
        assertNotNull(viewModel.uiState.value["m1"]?.error)
    }

    @Test
    fun toggleBeforeLoadingDoesNothing() {
        val viewModel = SolverMoodViewModel(GetMyMoodUseCase(repository), SetMyMoodUseCase(repository))

        viewModel.toggle("m1")

        coVerify(exactly = 0) { repository.setMyMood(any(), any()) }
    }

    @Test
    fun publisherReceivesTheMoodsAndKeepsThemIfARefreshFails() {
        val moods = listOf(SolverMood("s1", isSatisfied = false))
        coEvery { repository.getMoods("m1") } returns moods andThenThrows IllegalStateException("sin red")
        val viewModel = MoodAlertsViewModel(GetMissionMoodsUseCase(repository))

        viewModel.load("m1")
        viewModel.load("m1")

        assertEquals(moods, viewModel.moods.value)
    }

    @Test
    fun moodsAreUnknownUntilTheyAreLoaded() {
        coEvery { repository.getMoods("m1") } throws IllegalStateException("sin red")
        val viewModel = MoodAlertsViewModel(GetMissionMoodsUseCase(repository))

        viewModel.load("m1")

        assertNull(viewModel.moods.value)
    }

    @Test
    fun changingMissionDiscardsThePreviousMoods() {
        coEvery { repository.getMoods("m1") } returns listOf(SolverMood("s1", isSatisfied = false))
        coEvery { repository.getMoods("m2") } throws IllegalStateException("sin red")
        val viewModel = MoodAlertsViewModel(GetMissionMoodsUseCase(repository))

        viewModel.load("m1")
        viewModel.load("m2")

        assertNull(viewModel.moods.value)
    }
}
