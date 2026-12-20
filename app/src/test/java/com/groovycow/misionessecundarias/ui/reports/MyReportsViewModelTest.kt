package com.groovycow.misionessecundarias.ui.reports

import com.groovycow.misionessecundarias.domain.model.MyReport
import com.groovycow.misionessecundarias.domain.model.PublicReportStatus
import com.groovycow.misionessecundarias.domain.usecase.GetMyReportsUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class MyReportsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val getMyReports = mockk<GetMyReportsUseCase>()

    private fun report(status: PublicReportStatus) = MyReport("r1", "Misión", "Paseo", "Acoso", status, "2026-12-01T10:00:00Z")

    @Test
    fun cargaInicialMuestraLosReportes() {
        coEvery { getMyReports() } returns Result.success(listOf(report(PublicReportStatus.RECEIVED)))

        val state = MyReportsViewModel(getMyReports).uiState.value

        assertEquals(1, state.reports.size)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
    }

    @Test
    fun sinReportesQuedaVacioSinError() {
        coEvery { getMyReports() } returns Result.success(emptyList())

        val state = MyReportsViewModel(getMyReports).uiState.value

        assertEquals(emptyList<MyReport>(), state.reports)
        assertNull(state.errorMessage)
        assertFalse(state.isLoading)
    }

    @Test
    fun errorDeRedMuestraMensajeYReintentoRecupera() {
        coEvery { getMyReports() } returns Result.failure(IOException("http://secreto"))
        val vm = MyReportsViewModel(getMyReports)
        assertEquals("Sin conexión. Intenta de nuevo", vm.uiState.value.errorMessage)

        coEvery { getMyReports() } returns Result.success(listOf(report(PublicReportStatus.RECEIVED)))
        vm.refresh()

        assertNull(vm.uiState.value.errorMessage)
        assertEquals(1, vm.uiState.value.reports.size)
    }

    @Test
    fun errorDelServidorUsaMensajeGenericoSinDetallesTecnicos() {
        coEvery { getMyReports() } returns Result.failure(RuntimeException("Headers: Bearer abc"))

        assertEquals("No fue posible cargar tus reportes. Intenta de nuevo.", MyReportsViewModel(getMyReports).uiState.value.errorMessage)
    }

    @Test
    fun refreshReflejaElCambioDeEstado() {
        coEvery { getMyReports() } returns Result.success(listOf(report(PublicReportStatus.RECEIVED)))
        val vm = MyReportsViewModel(getMyReports)
        coEvery { getMyReports() } returns Result.success(listOf(report(PublicReportStatus.IN_REVIEW)))

        vm.refresh()

        assertEquals(PublicReportStatus.IN_REVIEW, vm.uiState.value.reports.single().publicStatus)
        assertFalse(vm.uiState.value.isRefreshing)
    }
}
