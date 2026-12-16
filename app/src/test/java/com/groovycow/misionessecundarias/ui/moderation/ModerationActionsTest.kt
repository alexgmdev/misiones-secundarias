package com.groovycow.misionessecundarias.ui.moderation

import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.model.ReportedUserProfile
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import com.groovycow.misionessecundarias.domain.usecase.GetReportedUserAuditUseCase
import com.groovycow.misionessecundarias.domain.usecase.MarkReportInReviewUseCase
import com.groovycow.misionessecundarias.domain.usecase.SetReportedMissionVisibilityUseCase
import com.groovycow.misionessecundarias.domain.usecase.SuspendReportedMissionUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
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

class ModerationActionsTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repo = mockk<ModerationRepository>()
    private val report = ModerationReport("r", "reporter", "Misión", "m", "Motivo")
    private val user = report.copy(targetType = "Usuario", targetId = "u")
    private val closed = report.copy(status = "Resuelto")
    private val visibility = SetReportedMissionVisibilityUseCase(repo)
    private val suspendMission = SuspendReportedMissionUseCase(repo)
    private val review = MarkReportInReviewUseCase(repo)
    private val audit = GetReportedUserAuditUseCase(repo)
    private val denied = ModerationValidationException(ModerationError.AccessDenied)

    @Test
    fun visibilityGuardsConcurrentChangesAndSyncsAfterwards() {
        val gate = CompletableDeferred<Boolean>()
        coEvery { repo.getUserRole() } returns "moderator"
        coEvery { repo.setReportedMissionHidden("r", true) } coAnswers { gate.await() }
        coEvery { repo.setReportedMissionHidden("r", false) } returns false
        val vm = ReportedMissionVisibilityViewModel(report, false, visibility)
        vm.setHidden(false)
        vm.setHidden(true)
        vm.setHidden(true)
        vm.syncVisibility(true)
        assertTrue(vm.uiState.value.isUpdating)
        assertFalse(vm.uiState.value.isHidden)
        gate.complete(true)
        assertTrue(vm.uiState.value.isHidden)
        vm.setHidden(false)
        assertFalse(vm.uiState.value.isHidden)
        assertNotNull(vm.uiState.value.message)
        vm.syncVisibility(false)
        vm.syncVisibility(true)
        assertTrue(vm.uiState.value.isHidden)
        assertNull(vm.uiState.value.message)
        coVerify(exactly = 1) { repo.setReportedMissionHidden("r", true) }
    }

    @Test
    fun closedReportsCannotHideOrSuspend() {
        val hidden = ReportedMissionVisibilityViewModel(closed, false, visibility)
        val mission = ReportedMissionSuspensionViewModel(closed, suspendMission)
        val account = ReportedUserSuspensionViewModel(user.copy(status = "Resuelto"), repo)
        hidden.setHidden(true)
        mission.suspend("Motivo")
        account.suspend("Motivo")
        assertFalse(hidden.uiState.value.isHidden)
        assertTrue(mission.uiState.value.hasError)
        assertTrue(account.uiState.value.hasError)
        coVerify(exactly = 0) { repo.getUserRole() }
        coVerify(exactly = 0) { repo.suspendReportedUser(any(), any()) }
    }

    @Test
    fun deniedActionsPreserveState() {
        coEvery { repo.getUserRole() } returns "user"
        val hidden = ReportedMissionVisibilityViewModel(report, false, visibility)
        val mission = ReportedMissionSuspensionViewModel(report, suspendMission)
        val status = ReportStatusActionViewModel(report, review)
        hidden.setHidden(true)
        mission.suspend("Motivo")
        status.markInReview()
        assertTrue(hidden.uiState.value.message.orEmpty().contains("permisos"))
        assertTrue(mission.uiState.value.message.orEmpty().contains("permisos"))
        assertTrue(status.uiState.value.feedback.orEmpty().contains("permisos"))
        assertFalse(hidden.uiState.value.isHidden)
        assertFalse(mission.uiState.value.isSuspended)
        assertFalse(status.uiState.value.refreshReports)
        coVerify(exactly = 0) { repo.setReportedMissionHidden(any(), any()) }
        coVerify(exactly = 0) { repo.suspendReportedMission(any(), any()) }
        coVerify(exactly = 0) { repo.markReportInReview(any()) }
    }

    @Test
    fun auditRequiresUserTargetRoleAndExistingProfile() {
        runTest {
            assertTrue(audit(report).exceptionOrNull() is IllegalArgumentException)
            coEvery { repo.getUserRole() } returns "user"
            assertTrue(audit(user).exceptionOrNull() is ModerationValidationException)
            coEvery { repo.getUserRole() } returns "moderator"
            coEvery { repo.getReportedUserProfile("u") } returns null
            assertNull(audit(user).getOrThrow())
            coVerify(exactly = 0) { repo.getReportsReceivedByUser(any()) }
            coEvery { repo.getReportedUserProfile("u") } returns ReportedUserProfile("u")
            coEvery { repo.getReportsReceivedByUser("u") } returns emptyList()
            coEvery { repo.getSanctionsForUser("u") } returns emptyList()
            assertEquals("u", audit(user).getOrThrow()?.profile?.id)
        }
    }

    @Test
    fun useCasesRejectInvalidTargetAndClosedStatusIndependentlyOfUi() {
        runTest {
            assertTrue(visibility(user, true).exceptionOrNull() is IllegalArgumentException)
            assertTrue(suspendMission(user, "Motivo").exceptionOrNull() is IllegalArgumentException)
            coEvery { repo.getUserRole() } returns "moderator"
            assertTrue(visibility(closed, true).exceptionOrNull() is IllegalStateException)
            assertTrue(suspendMission(closed, "Motivo").exceptionOrNull() is IllegalArgumentException)
            assertTrue(review(closed).exceptionOrNull() is IllegalStateException)
        }
    }

    @Test
    fun userSuspensionValidatesReasonAndPreventsRepeat() {
        val vm = ReportedUserSuspensionViewModel(user, repo)
        listOf("  ", "a".repeat(501)).forEach {
            vm.suspend(it)
            assertTrue(vm.uiState.value.hasError)
        }
        val gate = CompletableDeferred<Boolean>()
        val reason = "a".repeat(500)
        coEvery { repo.suspendReportedUser("r", reason) } coAnswers { gate.await() }
        vm.suspend(" $reason ")
        vm.suspend(reason)
        assertTrue(vm.uiState.value.isSuspending)
        gate.complete(true)
        vm.suspend(reason)
        assertTrue(vm.uiState.value.isSuspended)
        assertFalse(vm.uiState.value.isSuspending)
        assertFalse(vm.uiState.value.hasError)
        coVerify(exactly = 1) { repo.suspendReportedUser(any(), any()) }
    }

    @Test
    fun userSuspensionMapsErrorsAndPermitsRetry() {
        val vm = ReportedUserSuspensionViewModel(user, repo)
        val failures =
            listOf(
                denied to "permisos",
                IllegalArgumentException() to "Revisa",
                IllegalArgumentException("motivo inválido") to "motivo inválido",
                IllegalStateException(IOException()) to "Sin conexión",
                IllegalStateException() to "No se pudo",
            )
        failures.forEach { (error, expected) ->
            coEvery { repo.suspendReportedUser("r", "Motivo") } throws error
            vm.suspend("Motivo")
            assertTrue(vm.uiState.value.hasError)
            assertFalse(vm.uiState.value.isSuspending)
            assertFalse(vm.uiState.value.isSuspended)
            assertTrue(vm.uiState.value.message.orEmpty().contains(expected))
        }
    }

    @Test
    fun missionSuspensionValidatesReasonAndPreventsRepeat() {
        coEvery { repo.getUserRole() } returns "moderator"
        val vm = ReportedMissionSuspensionViewModel(report, suspendMission)
        listOf("  ", "a".repeat(501)).forEach {
            vm.suspend(it)
            assertTrue(vm.uiState.value.hasError)
        }
        val gate = CompletableDeferred<Boolean>()
        val reason = "a".repeat(500)
        coEvery { repo.suspendReportedMission("r", reason) } coAnswers { gate.await() }
        vm.suspend(" $reason ")
        vm.suspend(reason)
        assertTrue(vm.uiState.value.isSuspending)
        gate.complete(true)
        vm.suspend(reason)
        assertTrue(vm.uiState.value.isSuspended)
        assertFalse(vm.uiState.value.isSuspending)
        assertFalse(vm.uiState.value.hasError)
        coVerify(exactly = 1) { repo.suspendReportedMission(any(), any()) }
    }

    @Test
    fun missionSuspensionMapsErrorsAndPermitsRetry() {
        coEvery { repo.getUserRole() } returns "moderator"
        val vm = ReportedMissionSuspensionViewModel(report, suspendMission)
        val failures =
            listOf(
                denied to "permisos",
                IllegalArgumentException() to "Revisa",
                IllegalArgumentException("motivo inválido") to "motivo inválido",
                IllegalStateException(IOException()) to "Sin conexión",
                IllegalStateException() to "No se pudo",
            )
        failures.forEach { (error, expected) ->
            coEvery { repo.suspendReportedMission("r", "Motivo") } throws error
            vm.suspend("Motivo")
            assertTrue(vm.uiState.value.hasError)
            assertFalse(vm.uiState.value.isSuspending)
            assertFalse(vm.uiState.value.isSuspended)
            assertTrue(vm.uiState.value.message.orEmpty().contains(expected))
        }
    }

    @Test
    fun visibilityFailureRetainsPreviousValue() {
        val vm = ReportedMissionVisibilityViewModel(report, true, visibility)
        coEvery { repo.getUserRole() } returns "moderator"
        listOf(IllegalStateException(IOException()) to "Sin conexión", IllegalStateException() to "No se pudo").forEach { (error, text) ->
            coEvery { repo.setReportedMissionHidden("r", false) } throws error
            vm.setHidden(false)
            assertTrue(vm.uiState.value.hasError)
            assertTrue(vm.uiState.value.isHidden)
            assertFalse(vm.uiState.value.isUpdating)
            assertTrue(vm.uiState.value.message.orEmpty().contains(text))
        }
    }

    @Test
    fun markInReviewRefreshesOnlyOnceAfterSuccess() {
        val vm = ReportStatusActionViewModel(report, review)
        val gate = CompletableDeferred<ReportStatus>()
        coEvery { repo.getUserRole() } returns "moderator"
        coEvery { repo.markReportInReview("r") } coAnswers { gate.await() }
        vm.markInReview()
        vm.markInReview()
        assertTrue(vm.uiState.value.isUpdating)
        gate.complete(ReportStatus.EN_REVISION)
        vm.markInReview()
        assertEquals(ReportStatus.EN_REVISION, vm.uiState.value.status)
        assertTrue(vm.uiState.value.refreshReports)
        coVerify(exactly = 1) { repo.markReportInReview("r") }
    }

    @Test
    fun reviewErrorsLeaveReportPending() {
        val vm = ReportStatusActionViewModel(report, review)
        listOf(IOException() to "Sin conexión", IllegalStateException() to "No se pudo").forEach { (error, text) ->
            coEvery { repo.getUserRole() } throws error
            vm.markInReview()
            assertTrue(vm.uiState.value.hasError)
            assertFalse(vm.uiState.value.isUpdating)
            assertEquals(ReportStatus.PENDIENTE, vm.uiState.value.status)
            assertTrue(vm.uiState.value.feedback.orEmpty().contains(text))
        }
    }
}
