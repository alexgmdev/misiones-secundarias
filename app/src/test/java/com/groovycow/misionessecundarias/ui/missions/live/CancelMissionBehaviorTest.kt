package com.groovycow.misionessecundarias.ui.missions.live

import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import com.groovycow.misionessecundarias.domain.usecase.CancelMissionUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class CancelMissionBehaviorTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repo = mockk<MissionRepository>()
    private val vm = CancelMissionViewModel(CancelMissionUseCase(repo))

    @Test
    fun cancelsOnceAndResetsOnlyWhenConsumed() {
        val mission = Mission("m", "p", "Título", "Texto", modality = "remota", maxParticipants = 2, status = "Asignada")
        val gate = CompletableDeferred<Mission>()
        coEvery { repo.getMissionById("m") } returns mission
        coEvery { repo.cancelMission("m") } coAnswers { gate.await() }
        vm.cancel("m")
        vm.cancel("m")
        assertTrue(vm.uiState.value.isCancelling)
        gate.complete(mission.copy(status = "Cancelada"))
        vm.cancel("m")
        assertEquals("Cancelada", vm.uiState.value.cancelledMission?.status)
        coVerify(exactly = 1) { repo.cancelMission("m") }
        vm.consumeCancelledMission()
        assertEquals(CancelMissionUiState(), vm.uiState.value)
    }

    @Test
    fun distinguishesMissingMissionNetworkAndServerErrors() {
        coEvery { repo.getMissionById("m") } returns null
        vm.cancel("m")
        assertEquals(MissionError.NotFound, vm.uiState.value.error)
        vm.dismissError()
        assertNull(vm.uiState.value.error)
        coEvery { repo.getMissionById("m") } throws IllegalStateException(IOException())
        vm.cancel("m")
        assertEquals(MissionError.NoConnection, vm.uiState.value.error)
        coEvery { repo.getMissionById("m") } throws IllegalStateException()
        vm.cancel("m")
        assertEquals(MissionError.ServerError, vm.uiState.value.error)
        assertFalse(vm.uiState.value.isCancelling)
    }
}
