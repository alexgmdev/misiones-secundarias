package com.groovycow.misionessecundarias.ui.moderation

import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import com.groovycow.misionessecundarias.domain.usecase.GetReportedMissionContextUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetReportedUserAuditUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ModerationDetailBehaviorTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repo = mockk<ModerationRepository>()
    private val missions = mockk<MissionRepository>()
    private val report = ModerationReport("r", "reporter", "Misión", "m", "Motivo")
    private val context = GetReportedMissionContextUseCase(repo, missions)

    @Test
    fun loadingMissingAndSuspendedMissionHaveDifferentStates() {
        val vm = ReportedMissionDetailViewModel(report, context)
        vm.markMissionSuspended()
        assertEquals(ReportedMissionDetailUiState.Loading, vm.uiState.value)
        coEvery { repo.getUserRole() } returns "moderator"
        coEvery { missions.getMissionById("m") } returns null
        vm.load()
        vm.markMissionSuspended()
        assertEquals(ReportedMissionDetailUiState.Success(null), vm.uiState.value)
        val mission = Mission("m", "p", "Título", "Texto", modality = "campo", maxParticipants = 2, status = "Publicada")
        coEvery { missions.getMissionById("m") } returns mission
        vm.load()
        vm.markMissionSuspended()
        assertEquals(ReportedMissionDetailUiState.Success(mission.copy(status = "Suspendida", moderationHidden = true)), vm.uiState.value)
    }

    @Test
    fun invalidTargetNeverLoadsMission() {
        val vm = ReportedMissionDetailViewModel(report.copy(targetType = "Usuario"), context)
        vm.load()
        assertEquals(ReportedMissionDetailUiState.Error(ModerationError.ServerError), vm.uiState.value)
        coVerify(exactly = 0) { missions.getMissionById(any()) }
    }

    @Test
    fun detailsDistinguishAccessDenialFromConnectionAndServerFailures() {
        coEvery { repo.getUserRole() } returns "user"
        val mission = ReportedMissionDetailViewModel(report, context)
        val user = ReportedUserDetailViewModel(report.copy(targetType = "Usuario"), GetReportedUserAuditUseCase(repo))
        mission.load()
        assertEquals(ReportedMissionDetailUiState.AccessDenied, mission.uiState.value)
        assertEquals(ReportedUserDetailUiState.AccessDenied, user.uiState.value)
        coEvery { repo.getUserRole() } returns "moderator"
        coEvery { repo.getReportedUserProfile("m") } returns null
        user.load()
        assertEquals(ReportedUserDetailUiState.Success(null), user.uiState.value)
        val failures =
            listOf(IllegalStateException(IOException()) to ModerationError.NoConnection, IOException() to ModerationError.NoConnection)
        failures.forEach { (error, expected) ->
            coEvery { repo.getUserRole() } throws error
            mission.load()
            user.load()
            assertEquals(ReportedMissionDetailUiState.Error(expected), mission.uiState.value)
            assertEquals(ReportedUserDetailUiState.Error(expected), user.uiState.value)
        }
        coEvery { repo.getUserRole() } throws IllegalStateException()
        user.load()
        assertEquals(ReportedUserDetailUiState.Error(ModerationError.ServerError), user.uiState.value)
    }
}
