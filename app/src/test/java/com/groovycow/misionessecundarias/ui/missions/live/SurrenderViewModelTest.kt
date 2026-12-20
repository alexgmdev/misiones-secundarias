package com.groovycow.misionessecundarias.ui.missions.live

import com.groovycow.misionessecundarias.domain.model.SurrenderRequest
import com.groovycow.misionessecundarias.domain.model.SurrenderStatus
import com.groovycow.misionessecundarias.domain.repository.SurrenderRepository
import com.groovycow.misionessecundarias.domain.usecase.GetSurrenderRequestUseCase
import com.groovycow.misionessecundarias.domain.usecase.RequestSurrenderUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** Pruebas de HU-062: estado de la solicitud en el panel en vivo. */
class SurrenderViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<SurrenderRepository>()
    private val open = SurrenderRequest("r1", SurrenderStatus.OPEN)

    private fun viewModel() = SurrenderViewModel(GetSurrenderRequestUseCase(repository), RequestSurrenderUseCase(repository))

    @Test
    fun loadingAMissionWithoutRequestAllowsAskingForIt() {
        coEvery { repository.getLatest("m1") } returns null
        val viewModel = viewModel()

        viewModel.load("m1")

        assertEquals(true, viewModel.uiState.value.isLoaded)
        assertNull(viewModel.uiState.value.request)
    }

    @Test
    fun requestingShowsTheOpenVote() {
        coEvery { repository.getLatest("m1") } returns null andThen open
        coEvery { repository.request("m1") } returns Unit
        val viewModel = viewModel()
        viewModel.load("m1")

        viewModel.request("m1")

        assertEquals(open, viewModel.uiState.value.request)
        assertEquals(false, viewModel.uiState.value.isSending)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun aFailedRequestShowsAnError() {
        coEvery { repository.getLatest("m1") } returns null
        coEvery { repository.request("m1") } throws IllegalStateException("sin red")
        val viewModel = viewModel()
        viewModel.load("m1")

        viewModel.request("m1")

        assertNotNull(viewModel.uiState.value.error)
        assertEquals(false, viewModel.uiState.value.isSending)
    }

    @Test
    fun aFailedRefreshKeepsTheCurrentRequest() {
        coEvery { repository.getLatest("m1") } returns open andThenThrows IllegalStateException("sin red")
        val viewModel = viewModel()

        viewModel.load("m1")
        viewModel.load("m1")

        assertEquals(open, viewModel.uiState.value.request)
    }

    @Test
    fun changingMissionDiscardsThePreviousState() {
        coEvery { repository.getLatest("m1") } returns open
        coEvery { repository.getLatest("m2") } throws IllegalStateException("sin red")
        val viewModel = viewModel()

        viewModel.load("m1")
        viewModel.load("m2")

        assertEquals(false, viewModel.uiState.value.isLoaded)
        assertNull(viewModel.uiState.value.request)
    }
}
