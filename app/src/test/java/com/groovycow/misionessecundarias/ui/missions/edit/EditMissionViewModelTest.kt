package com.groovycow.misionessecundarias.ui.missions.edit

import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionDateChangeResult
import com.groovycow.misionessecundarias.domain.model.MissionDetailsUpdate
import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.model.MissionForumProposal
import com.groovycow.misionessecundarias.domain.model.MissionValidationException
import com.groovycow.misionessecundarias.domain.model.PublisherProfile
import com.groovycow.misionessecundarias.domain.usecase.ProposeMissionDateChangeUseCase
import com.groovycow.misionessecundarias.domain.usecase.UpdateMissionDetailsUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime

class EditMissionViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val useCase = mockk<UpdateMissionDetailsUseCase>()
    private val proposeDateChangeUseCase = mockk<ProposeMissionDateChangeUseCase>()
    private val viewModel = EditMissionViewModel(useCase, proposeDateChangeUseCase)

    @Test
    fun loadFillsFieldsFromMission() {
        viewModel.load(mission())

        val state = viewModel.uiState.value
        assertEquals("m1", state.missionId)
        assertEquals("Siembra", state.title)
        assertEquals("Guantes", state.requirements)
        assertEquals("Hidratación", state.reward)
    }

    @Test
    fun blankFieldsAreRejectedWithoutCallingUseCase() {
        viewModel.load(mission())
        viewModel.onDescriptionChange(" ")

        viewModel.save()

        assertEquals(MissionError.InvalidDetails, viewModel.uiState.value.error)
        coVerify(exactly = 0) { useCase(any(), any()) }
    }

    @Test
    fun successfulSaveExposesUpdatedMission() =
        runTest {
            val updated = mission().copy(title = "Siembra corregida")
            coEvery { useCase("m1", any()) } returns Result.success(updated)
            viewModel.load(mission())
            viewModel.onTitleChange("Siembra corregida")

            viewModel.save()

            assertEquals(updated, viewModel.uiState.value.savedMission)
            assertFalse(viewModel.uiState.value.isSaving)
            coVerify(exactly = 1) {
                useCase("m1", match<MissionDetailsUpdate> { it.title == "Siembra corregida" })
            }
        }

    @Test
    fun acceptedParticipantsErrorIsShown() =
        runTest {
            coEvery { useCase("m1", any()) } returns
                Result.failure(MissionValidationException(MissionError.HasAcceptedParticipants))
            viewModel.load(mission())

            viewModel.save()

            assertEquals(MissionError.HasAcceptedParticipants, viewModel.uiState.value.error)
            assertNull(viewModel.uiState.value.savedMission)
        }

    @Test
    fun networkFailureKeepsFormAndShowsConnectionError() =
        runTest {
            coEvery { useCase("m1", any()) } returns Result.failure(IOException("offline"))
            viewModel.load(mission())

            viewModel.save()

            assertEquals(MissionError.NoConnection, viewModel.uiState.value.error)
            assertEquals("Siembra", viewModel.uiState.value.title)
        }

    @Test
    fun dateChangeWithoutDateShowsRequiredError() {
        viewModel.load(mission())

        viewModel.proposeDateChange()

        assertEquals(MissionError.DateRequired, viewModel.uiState.value.dateChangeError)
        coVerify(exactly = 0) { proposeDateChangeUseCase(any()) }
    }

    @Test
    fun dateChangeWithoutTimeShowsRequiredError() {
        viewModel.load(mission())
        viewModel.onDateChange(LocalDate.of(2026, 11, 20))

        viewModel.proposeDateChange()

        assertEquals(MissionError.TimeRequired, viewModel.uiState.value.dateChangeError)
        coVerify(exactly = 0) { proposeDateChangeUseCase(any()) }
    }

    @Test
    fun voteOpenedExposesMessage() =
        runTest {
            coEvery { proposeDateChangeUseCase(any()) } returns
                Result.success(MissionDateChangeResult.VoteOpened(proposal()))
            viewModel.load(mission())
            viewModel.onDateChange(LocalDate.of(2026, 11, 20))
            viewModel.onTimeChange(LocalTime.of(16, 0))
            viewModel.onReasonChange("Clima adverso")

            viewModel.proposeDateChange()

            assertEquals(
                "Se abrió la votación en el foro: Cambio de fecha: 20/11/2026 16:00",
                viewModel.uiState.value.dateChangeMessage,
            )
            assertFalse(viewModel.uiState.value.isProposingDateChange)
            assertNull(viewModel.uiState.value.savedMission)
            coVerify(exactly = 1) {
                proposeDateChangeUseCase(
                    match {
                        it.missionId == "m1" &&
                            it.date == LocalDate.of(2026, 11, 20) &&
                            it.time == LocalTime.of(16, 0) &&
                            it.reason == "Clima adverso"
                    },
                )
            }
        }

    @Test
    fun directDateUpdateExposesSavedMission() =
        runTest {
            val updated = mission().copy(dateTime = "2026-11-20T16:00:00-05:00")
            coEvery { proposeDateChangeUseCase(any()) } returns
                Result.success(MissionDateChangeResult.DateUpdated(updated))
            viewModel.load(mission())
            viewModel.onDateChange(LocalDate.of(2026, 11, 20))
            viewModel.onTimeChange(LocalTime.of(16, 0))

            viewModel.proposeDateChange()

            assertEquals(updated, viewModel.uiState.value.savedMission)
            assertFalse(viewModel.uiState.value.isProposingDateChange)
        }

    @Test
    fun dateChangeFailureMapsValidationError() =
        runTest {
            coEvery { proposeDateChangeUseCase(any()) } returns
                Result.failure(MissionValidationException(MissionError.DateInPast))
            viewModel.load(mission())
            viewModel.onDateChange(LocalDate.of(2026, 11, 20))
            viewModel.onTimeChange(LocalTime.of(16, 0))

            viewModel.proposeDateChange()

            assertEquals(MissionError.DateInPast, viewModel.uiState.value.dateChangeError)
            assertFalse(viewModel.uiState.value.isProposingDateChange)
        }

    private fun proposal() =
        MissionForumProposal(
            id = "pr1",
            missionId = "m1",
            authorId = "p1",
            title = "Cambio de fecha: 20/11/2026 16:00",
            description = "El publicador propone cambiar la fecha de la misión.",
            optionFor = "Nueva fecha: 20/11/2026 16:00",
            optionAgainst = "Mantener: 15/11/2026 10:00",
            createdAt = "2026-11-10T10:00:00Z",
        )

    private fun mission() =
        Mission(
            id = "m1",
            publisherId = "p1",
            title = "Siembra",
            description = "Jornada de siembra",
            requirements = "Guantes",
            category = "Medio ambiente",
            modality = "remota",
            dateTime = "2026-11-15T10:00:00-05:00",
            reward = "Hidratación",
            maxParticipants = 4,
            status = "Publicada",
            publisherProfile = PublisherProfile(fullName = "Juan Ante"),
        )
}
