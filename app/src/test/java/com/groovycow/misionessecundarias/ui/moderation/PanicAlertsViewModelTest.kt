package com.groovycow.misionessecundarias.ui.moderation

import com.groovycow.misionessecundarias.domain.model.PanicAlert
import com.groovycow.misionessecundarias.domain.usecase.GetPanicAlertsUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PanicAlertsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val getAlerts = mockk<GetPanicAlertsUseCase>()

    @Test
    fun loadShowsAlertsMostRecentFirstAsReturnedByUseCase() {
        val alerts =
            listOf(
                PanicAlert("2", "m", "Mudanza", "u", "Rayo", 3.45123, -76.53, 8f, "2026-12-02T12:00:00Z"),
                PanicAlert("1", "m", "Mudanza", "u", "Rayo", null, null, null, "2026-12-02T10:00:00Z"),
            )
        coEvery { getAlerts() } returns Result.success(alerts)
        val vm = PanicAlertsViewModel(getAlerts)

        vm.load()

        val state = vm.uiState.value
        assertEquals(listOf("2", "1"), state.alerts.map { it.id })
        assertTrue(state.isVisible)
        assertFalse(state.isLoading)
    }

    @Test
    fun noAlertsHidesSection() {
        coEvery { getAlerts() } returns Result.success(emptyList())
        val vm = PanicAlertsViewModel(getAlerts)

        vm.load()

        assertFalse(vm.uiState.value.isVisible)
    }

    @Test
    fun failureHidesSection() {
        coEvery { getAlerts() } returns Result.failure(IllegalStateException("x"))
        val vm = PanicAlertsViewModel(getAlerts)

        vm.load()

        assertFalse(vm.uiState.value.isVisible)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun alertWithoutLocationSaysUnavailable() {
        val noLocation = PanicAlert("1", "m", "Mudanza", "u", "Rayo", null, null, null, "t")
        val withLocation = PanicAlert("2", "m", "Mudanza", "u", "Rayo", 3.45123, -76.5, 8f, "t")

        assertEquals("Ubicación no disponible", noLocation.coordinatesLabel)
        assertFalse(noLocation.hasLocation)
        assertEquals("3.45123, -76.50000", withLocation.coordinatesLabel)
        assertTrue(withLocation.hasLocation)
    }
}
