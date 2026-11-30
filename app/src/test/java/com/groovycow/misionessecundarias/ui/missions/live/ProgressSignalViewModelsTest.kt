package com.groovycow.misionessecundarias.ui.missions.live

import com.groovycow.misionessecundarias.domain.model.ProgressSignal
import com.groovycow.misionessecundarias.domain.model.ProgressSignalKind
import com.groovycow.misionessecundarias.domain.repository.ProgressSignalRepository
import com.groovycow.misionessecundarias.domain.usecase.GetProgressSignalsUseCase
import com.groovycow.misionessecundarias.domain.usecase.SendProgressSignalUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Pruebas de HU-058 y HU-059: envío de la señal y recepción en el panel. */
class ProgressSignalViewModelsTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<ProgressSignalRepository>()

    private fun sender() = SendSignalViewModel(SendProgressSignalUseCase(repository))

    @Test
    fun sendingShowsAConfirmationForThatMission() {
        coEvery { repository.send("m1", ProgressSignalKind.POSITIVE) } returns Unit
        val viewModel = sender()

        viewModel.send("m1", ProgressSignalKind.POSITIVE)

        val state = viewModel.uiState.value.getValue("m1")
        assertEquals("Avance enviado al publicador.", state.message)
        assertEquals(false, state.isError)
        assertEquals(false, state.isSending)
        assertTrue("m2" !in viewModel.uiState.value)
        coVerify(exactly = 1) { repository.send("m1", ProgressSignalKind.POSITIVE) }
    }

    @Test
    fun sendingASetbackShowsItsOwnConfirmation() {
        coEvery { repository.send("m1", ProgressSignalKind.NEGATIVE) } returns Unit
        val viewModel = sender()

        viewModel.send("m1", ProgressSignalKind.NEGATIVE)

        assertEquals("Contratiempo enviado al publicador.", viewModel.uiState.value.getValue("m1").message)
        coVerify(exactly = 1) { repository.send("m1", ProgressSignalKind.NEGATIVE) }
    }

    @Test
    fun failedSendShowsAnError() {
        coEvery { repository.send("m1", ProgressSignalKind.POSITIVE) } throws IllegalStateException("sin red")
        val viewModel = sender()

        viewModel.send("m1", ProgressSignalKind.POSITIVE)

        assertEquals(true, viewModel.uiState.value.getValue("m1").isError)
    }

    @Test
    fun panelKeepsTheSignalsIfARefreshFails() {
        val signals = listOf(ProgressSignal("1", "s1", ProgressSignalKind.POSITIVE))
        coEvery { repository.getSignals("m1") } returns signals andThenThrows IllegalStateException("sin red")
        val viewModel = ProgressSignalsViewModel(GetProgressSignalsUseCase(repository))

        viewModel.load("m1")
        viewModel.load("m1")

        assertEquals(signals, viewModel.signals.value)
    }

    @Test
    fun panelDiscardsTheSignalsOfAnotherMission() {
        coEvery { repository.getSignals("m1") } returns listOf(ProgressSignal("1", "s1", ProgressSignalKind.POSITIVE))
        coEvery { repository.getSignals("m2") } throws IllegalStateException("sin red")
        val viewModel = ProgressSignalsViewModel(GetProgressSignalsUseCase(repository))

        viewModel.load("m1")
        viewModel.load("m2")

        assertNull(viewModel.signals.value)
    }
}
