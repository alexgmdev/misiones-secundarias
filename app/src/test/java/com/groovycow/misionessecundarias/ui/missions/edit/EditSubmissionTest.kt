package com.groovycow.misionessecundarias.ui.missions.edit

import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionDateChangeResult
import com.groovycow.misionessecundarias.domain.model.MissionDetailsUpdate
import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.model.MissionForumProposal
import com.groovycow.misionessecundarias.domain.usecase.ProposeMissionDateChangeUseCase
import com.groovycow.misionessecundarias.domain.usecase.UpdateMissionDetailsUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime

class EditSubmissionTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val update = mockk<UpdateMissionDetailsUseCase>()
    private val propose = mockk<ProposeMissionDateChangeUseCase>()
    private val vm = EditMissionViewModel(update, propose)
    private val mission =
        Mission(
            id = "m",
            publisherId = "p",
            title = "Taller",
            description = "Texto",
            requirements = "Agua",
            modality = "remota",
            maxParticipants = 2,
            status = "Publicada",
        )

    @Test
    fun detailsCannotChangeWhilePendingOrAfterSubmission() {
        vm.load(mission)
        vm.onCategoryChange("Arte")
        vm.onRewardChange("Fruta")
        val gate = CompletableDeferred<Result<Mission>>()
        val expected = MissionDetailsUpdate("Taller", "Texto", "Agua", "Arte", "Fruta")
        coEvery { update("m", expected) } coAnswers { gate.await() }
        vm.save()
        assertTrue(vm.uiState.value.isSaving)
        vm.onTitleChange("Otro")
        vm.save()
        gate.complete(Result.success(mission.copy(title = "Guardado")))
        assertEquals("Guardado", vm.uiState.value.savedMission?.title)
        vm.onTitleChange("Otro")
        vm.onReasonChange("Otro")
        vm.save()
        assertEquals("", vm.uiState.value.dateChangeReason)
        assertEquals("Taller", vm.uiState.value.title)
        coVerify(exactly = 1) { update(any(), any()) }
        vm.load(mission.copy(title = "Guardado"))
        assertNull(vm.uiState.value.savedMission)
        assertEquals("Guardado", vm.uiState.value.title)
    }

    @Test
    fun validationAndTransportErrorsAllowRetry() {
        vm.load(mission.copy(requirements = null))
        vm.save()
        assertEquals(MissionError.InvalidDetails, vm.uiState.value.error)
        vm.onRequirementsChange("Materiales")
        vm.onDescriptionChange(" ")
        vm.save()
        assertEquals(MissionError.InvalidDetails, vm.uiState.value.error)
        vm.onDescriptionChange("Descripción")
        coEvery { update(any(), any()) } returns Result.failure(IllegalStateException(IOException()))
        vm.save()
        assertEquals(MissionError.NoConnection, vm.uiState.value.error)
        coEvery { update(any(), any()) } returns Result.failure(IllegalStateException())
        vm.save()
        assertEquals(MissionError.ServerError, vm.uiState.value.error)
        assertFalse(vm.uiState.value.isSaving)
    }

    @Test
    fun dateProposalCannotBeRepeatedDuringSubmissionOrAfterVoteOpens() {
        vm.load(mission)
        vm.proposeDateChange()
        assertEquals(MissionError.DateRequired, vm.uiState.value.dateChangeError)
        vm.onDateChange(LocalDate.of(2030, 1, 1))
        vm.proposeDateChange()
        assertEquals(MissionError.TimeRequired, vm.uiState.value.dateChangeError)
        vm.onTimeChange(LocalTime.NOON)
        vm.onReasonChange("Cambio de horario")
        val gate = CompletableDeferred<Result<MissionDateChangeResult>>()
        coEvery { propose(any()) } coAnswers { gate.await() }
        vm.proposeDateChange()
        vm.onReasonChange("Otro")
        vm.proposeDateChange()
        assertEquals("Cambio de horario", vm.uiState.value.dateChangeReason)
        val poll = MissionForumProposal("q", "m", "u", "Fecha", "Cambio", "Sí", "No", "2026")
        gate.complete(Result.success(MissionDateChangeResult.VoteOpened(poll)))
        vm.proposeDateChange()
        assertNotNull(vm.uiState.value.dateChangeMessage)
        assertNull(vm.uiState.value.dateChangeDate)
        coVerify(exactly = 1) { propose(any()) }
        vm.load(mission)
        assertNull(vm.uiState.value.dateChangeMessage)
    }
}
