package com.groovycow.misionessecundarias.ui.missions.live

import com.groovycow.misionessecundarias.domain.model.ParticipantAlert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Pruebas de HU-061: notificación emergente de alertas nuevas. */
class AlertPopupViewModelTest {
    private fun alert(key: String) = ParticipantAlert(key, "10:00 · ana reportó un avance", isConcern = false)

    private val viewModel = AlertPopupViewModel()

    @Test
    fun alertsAlreadyThereWhenThePanelOpensDoNotPopUp() {
        viewModel.update("m1", listOf(alert("1")))

        assertNull(viewModel.popup.value)
    }

    @Test
    fun aNewAlertPopsUpOnlyOnce() {
        viewModel.update("m1", listOf(alert("1")))
        viewModel.update("m1", listOf(alert("2"), alert("1")))

        assertEquals(alert("2"), viewModel.popup.value)

        viewModel.dismiss()
        viewModel.update("m1", listOf(alert("2"), alert("1")))

        assertNull(viewModel.popup.value)
    }

    @Test
    fun anUnreadPopupStaysWhileNothingNewArrives() {
        viewModel.update("m1", emptyList())
        viewModel.update("m1", listOf(alert("1")))
        viewModel.update("m1", listOf(alert("1")))

        assertEquals(alert("1"), viewModel.popup.value)
    }

    @Test
    fun changingMissionStartsOver() {
        viewModel.update("m1", emptyList())
        viewModel.update("m1", listOf(alert("1")))
        viewModel.update("m2", listOf(alert("9")))

        assertNull(viewModel.popup.value)
    }
}
