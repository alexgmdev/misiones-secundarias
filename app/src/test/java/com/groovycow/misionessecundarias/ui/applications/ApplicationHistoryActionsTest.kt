package com.groovycow.misionessecundarias.ui.applications

import com.groovycow.misionessecundarias.domain.model.AppliedMission
import com.groovycow.misionessecundarias.domain.model.MyApplication
import com.groovycow.misionessecundarias.domain.model.PauseKind
import com.groovycow.misionessecundarias.domain.model.PostMissionSummary
import com.groovycow.misionessecundarias.domain.usecase.CancelApplicationUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetActivePausesUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyApplicationsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPostMissionSummaryUseCase
import com.groovycow.misionessecundarias.domain.usecase.VerifyMissionCompletionUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ApplicationHistoryActionsTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val load = mockk<GetMyApplicationsUseCase>()
    private val cancel = mockk<CancelApplicationUseCase>()
    private val pauses = mockk<GetActivePausesUseCase>()
    private val summary = mockk<GetPostMissionSummaryUseCase>()
    private val vm = MyApplicationsViewModel(load, cancel, pauses, summary)
    private val active = MyApplication("a", "m", "Aceptado", "2026", AppliedMission("m", "Taller", null, "En progreso"))
    private val pending = MyApplication("b", "n", "Postulado", "2026", AppliedMission("n", "Otro", null, "Publicada"))

    @Test
    fun pausesAreScopedToAcceptedLiveMissionsAndRetainedOnFailure() {
        val completed = active.copy(id = "c", mission = active.mission.copy(status = "Completada"))
        val expected = mapOf("m" to setOf(PauseKind.HYDRATION))
        coEvery { load() } returns Result.success(listOf(active, pending, completed))
        coEvery { pauses(listOf("m")) } returns Result.success(expected)
        vm.loadApplications()
        assertEquals(expected, vm.uiState.value.activePauses)
        coEvery { pauses(listOf("m")) } returns Result.failure(IOException())
        vm.refreshPauses()
        assertEquals(expected, vm.uiState.value.activePauses)
    }

    @Test
    fun cancellationRemovesOnlyTargetAndBlocksConcurrentActions() {
        val gate = CompletableDeferred<Result<Unit>>()
        coEvery { load() } returns Result.success(listOf(active, pending))
        coEvery { pauses(any()) } returns Result.success(emptyMap())
        coEvery { cancel("b") } coAnswers { gate.await() }
        vm.loadApplications()
        vm.cancelApplication("b")
        vm.cancelApplication("a")
        assertEquals("b", vm.uiState.value.cancellingApplicationId)
        gate.complete(Result.success(Unit))
        assertEquals(listOf(active), vm.uiState.value.applications)
        assertNotNull(vm.uiState.value.actionMessage)
        assertNull(vm.uiState.value.cancellingApplicationId)
        coVerify(exactly = 1) { cancel(any()) }
    }

    @Test
    fun failedActionsKeepEntriesAndCanBeDismissed() {
        coEvery { load() } returns Result.failure(IOException())
        vm.loadApplications()
        assertNotNull(vm.uiState.value.error)
        vm.dismissNotice()
        assertNull(vm.uiState.value.error)
        coEvery { load() } returns Result.success(listOf(pending))
        coEvery { pauses(any()) } returns Result.success(emptyMap())
        coEvery { cancel("b") } returns Result.failure(IOException())
        vm.loadApplications()
        vm.cancelApplication("b")
        assertTrue(vm.uiState.value.isActionError)
        assertEquals(listOf(pending), vm.uiState.value.applications)
        vm.dismissNotice()
        assertFalse(vm.uiState.value.isActionError)
        assertNull(vm.uiState.value.actionMessage)
    }

    @Test
    fun summaryDoesNotRequireAReflection() {
        runTest {
            val expected = PostMissionSummary("Taller", null)
            coEvery { summary("m") } returns Result.success(expected)
            assertEquals(expected, vm.loadPostMissionSummary("m").getOrThrow())
        }
    }

    @Test
    fun pendingVerificationCannotSwitchMissionOrChangeCode() {
        val verify = mockk<VerifyMissionCompletionUseCase>()
        val gate = CompletableDeferred<Boolean>()
        coEvery { verify("m", "1234") } coAnswers { gate.await() }
        val dialog = MissionCompletionVerificationViewModel(verify)
        dialog.clear()
        dialog.submit()
        dialog.open("m")
        dialog.submit()
        dialog.changeCode("1234")
        dialog.submit()
        dialog.dismiss()
        dialog.open("n")
        dialog.changeCode("5678")
        dialog.submit()
        assertEquals("m", dialog.uiState.value.missionId)
        assertEquals("1234", dialog.uiState.value.code)
        gate.complete(true)
        dialog.changeCode("7890")
        assertTrue(dialog.uiState.value.isVerified)
        assertEquals("", dialog.uiState.value.code)
        dialog.dismiss()
        assertNull(dialog.uiState.value.missionId)
        coVerify(exactly = 1) { verify(any(), any()) }
    }
}
