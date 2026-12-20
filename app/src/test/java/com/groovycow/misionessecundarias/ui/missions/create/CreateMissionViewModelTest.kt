package com.groovycow.misionessecundarias.ui.missions.create

import com.groovycow.misionessecundarias.domain.model.CapacityPolicy
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.model.MissionField
import com.groovycow.misionessecundarias.domain.model.MissionModality
import com.groovycow.misionessecundarias.domain.model.MissionSessionRequiredException
import com.groovycow.misionessecundarias.domain.usecase.CreateMissionUseCase
import com.groovycow.misionessecundarias.domain.usecase.DeleteMissionDraftUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyDraftsUseCase
import com.groovycow.misionessecundarias.domain.usecase.UpdateMissionDraftUseCase
import com.groovycow.misionessecundarias.domain.validation.MissionDraftValidator
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class CreateMissionViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val createMissionUseCase = mockk<CreateMissionUseCase>()
    private val updateMissionDraftUseCase = mockk<UpdateMissionDraftUseCase>()
    private val getMyDraftsUseCase = mockk<GetMyDraftsUseCase>()
    private val deleteMissionDraftUseCase = mockk<DeleteMissionDraftUseCase>()
    private val validator =
        MissionDraftValidator(
            Clock.fixed(Instant.parse("2026-11-05T17:00:00Z"), ZoneId.of("America/Bogota")),
        )

    @Before
    fun setUpDrafts() {
        coEvery { getMyDraftsUseCase() } returns Result.success(emptyList())
    }

    @Test
    fun invalidDraftShowsFieldErrorsAndDoesNotCallUseCase() {
        val viewModel = newViewModel()
        viewModel.onModalitySelected(MissionModality.CAMPO)

        viewModel.saveDraft()

        assertEquals(MissionError.Required, viewModel.uiState.value.fieldErrors[MissionField.TITLE])
        assertFalse(viewModel.uiState.value.isSaving)
        coVerify(exactly = 0) { createMissionUseCase(any()) }
    }

    @Test
    fun validDraftCallsUseCaseAndExposesSavedMission() {
        val viewModel = newViewModel()
        viewModel.fillValidDraft()
        coEvery { createMissionUseCase(any()) } returns Result.success(createdMission)

        viewModel.saveDraft()

        assertEquals(createdMission, viewModel.uiState.value.savedMission)
        assertFalse(viewModel.uiState.value.isSaving)
        coVerify(exactly = 1) { createMissionUseCase(any()) }
    }

    @Test
    fun savingGuardPreventsDuplicateSubmission() {
        val viewModel = newViewModel()
        viewModel.fillValidDraft()
        val gate = CompletableDeferred<Result<Mission>>()
        coEvery { createMissionUseCase(any()) } coAnswers { gate.await() }

        viewModel.saveDraft()
        viewModel.saveDraft()

        assertTrue(viewModel.uiState.value.isSaving)
        coVerify(exactly = 1) { createMissionUseCase(any()) }

        gate.complete(Result.success(createdMission))

        assertEquals(createdMission, viewModel.uiState.value.savedMission)
    }

    @Test
    fun networkFailureKeepsDraftAndSetsConnectionError() {
        val viewModel = newViewModel()
        viewModel.fillValidDraft()
        coEvery { createMissionUseCase(any()) } returns Result.failure(IOException("offline"))

        viewModel.saveDraft()

        assertEquals("Siembra en Parque Dog", viewModel.uiState.value.title)
        assertEquals(MissionError.NoConnection, viewModel.uiState.value.submissionError)
        assertNull(viewModel.uiState.value.savedMission)
    }

    @Test
    fun unexpectedFailureSetsServerErrorWithoutClearingDraft() {
        val viewModel = newViewModel()
        viewModel.fillValidDraft()
        coEvery { createMissionUseCase(any()) } returns Result.failure(IllegalStateException("server"))

        viewModel.saveDraft()

        assertEquals("Siembra en Parque Dog", viewModel.uiState.value.title)
        assertEquals(MissionError.ServerError, viewModel.uiState.value.submissionError)
    }

    @Test
    fun missingSessionShowsAuthenticationErrorWithoutClearingDraft() {
        val viewModel = newViewModel()
        viewModel.fillValidDraft()
        coEvery { createMissionUseCase(any()) } returns Result.failure(MissionSessionRequiredException())

        viewModel.saveDraft()

        assertEquals(MissionError.SessionRequired, viewModel.uiState.value.submissionError)
        assertEquals("Siembra en Parque Dog", viewModel.uiState.value.title)
        assertNull(viewModel.uiState.value.savedMission)
    }

    @Test
    fun validDraftPreviewShowsTheSameDataWithoutPersisting() {
        val viewModel = newViewModel()
        viewModel.fillValidDraft()
        viewModel.onRewardChange("Hidratación y fruta")

        viewModel.onPreview()

        val preview = viewModel.uiState.value.previewDraft
        assertNotNull(preview)
        assertEquals("Hidratación y fruta", preview?.reward)
        assertFalse(viewModel.uiState.value.isSaving)
        coVerify(exactly = 0) { createMissionUseCase(any()) }
    }

    @Test
    fun invalidPreviewShowsFieldErrorsAndDoesNotOpenPreview() {
        val viewModel = newViewModel()
        viewModel.onModalitySelected(MissionModality.CAMPO)

        viewModel.onPreview()

        assertNull(viewModel.uiState.value.previewDraft)
        assertEquals(MissionError.Required, viewModel.uiState.value.fieldErrors[MissionField.TITLE])
    }

    @Test
    fun rewardIsIncludedInThePersistedDraft() {
        val viewModel = newViewModel()
        viewModel.fillValidDraft()
        viewModel.onRewardChange("Certificado y refrigerio")
        val draftSlot = slot<com.groovycow.misionessecundarias.domain.model.CreateMissionDraft>()
        coEvery { createMissionUseCase(capture(draftSlot)) } returns Result.success(createdMission)

        viewModel.saveDraft()

        assertEquals("Certificado y refrigerio", draftSlot.captured.reward)
    }

    @Test
    fun capacityPolicyIsIncludedInThePersistedDraft() {
        val viewModel = newViewModel()
        viewModel.fillValidDraft()
        viewModel.onCapacityPolicyChange(CapacityPolicy.LISTA_ESPERA)
        val draftSlot = slot<com.groovycow.misionessecundarias.domain.model.CreateMissionDraft>()
        coEvery { createMissionUseCase(capture(draftSlot)) } returns Result.success(createdMission)

        viewModel.saveDraft()

        assertEquals(CapacityPolicy.LISTA_ESPERA, draftSlot.captured.capacityPolicy)
    }

    @Test
    fun draftsOfTheAccountAreExposedForTheDraftsSection() {
        val draft = createdMission.copy(status = "Borrador", location = "POINT(-76.53 3.45)")
        coEvery { getMyDraftsUseCase() } returns Result.success(listOf(draft))

        val viewModel = newViewModel()

        assertEquals(listOf(draft), viewModel.uiState.value.drafts)
        assertFalse(viewModel.uiState.value.isLoadingDrafts)
    }

    @Test
    fun selectingDraftPrefillsTheFormAndSavesWithUpdate() {
        val draft = createdMission.copy(status = "Borrador", location = "POINT(-76.53 3.45)")
        coEvery { getMyDraftsUseCase() } returns Result.success(listOf(draft))
        val viewModel = newViewModel()
        val draftSlot = slot<com.groovycow.misionessecundarias.domain.model.CreateMissionDraft>()
        coEvery { updateMissionDraftUseCase(draft.id, capture(draftSlot)) } returns Result.success(draft)

        viewModel.onDraftSelected(draft)
        viewModel.saveDraft()

        assertEquals(draft.id, viewModel.uiState.value.editingDraftId)
        assertEquals(draft.title, viewModel.uiState.value.title)
        assertEquals("3.45", viewModel.uiState.value.latitude)
        assertEquals("-76.53", viewModel.uiState.value.longitude)
        coVerify(exactly = 1) { updateMissionDraftUseCase(eq(draft.id), any()) }
        coVerify(exactly = 0) { createMissionUseCase(any()) }
        assertEquals("Siembra en Parque Dog", draftSlot.captured.title)
    }

    @Test
    fun selectingConsensusDraftKeepsConsensusFlagAndWithoutDateTime() {
        val draft =
            createdMission.copy(
                status = "Borrador",
                consensusDate = true,
                dateTime = null,
                location = "POINT(-76.53 3.45)",
            )
        coEvery { getMyDraftsUseCase() } returns Result.success(listOf(draft))
        val viewModel = newViewModel()

        viewModel.onDraftSelected(draft)

        assertTrue(viewModel.uiState.value.consensusDate)
        assertNull(viewModel.uiState.value.date)
        assertNull(viewModel.uiState.value.time)
    }

    @Test
    fun selectingWaitingListDraftKeepsItsCapacityPolicyWhenSaving() {
        val draft = createdMission.copy(status = "Borrador", location = "POINT(-76.53 3.45)", capacityPolicy = "lista_espera")
        coEvery { getMyDraftsUseCase() } returns Result.success(listOf(draft))
        val viewModel = newViewModel()
        val draftSlot = slot<com.groovycow.misionessecundarias.domain.model.CreateMissionDraft>()
        coEvery { updateMissionDraftUseCase(draft.id, capture(draftSlot)) } returns Result.success(draft)

        viewModel.onDraftSelected(draft)
        viewModel.saveDraft()

        assertEquals(CapacityPolicy.LISTA_ESPERA, viewModel.uiState.value.capacityPolicy)
        assertEquals(CapacityPolicy.LISTA_ESPERA, draftSlot.captured.capacityPolicy)
    }

    @Test
    fun deletingDraftRemovesItFromTheAccountDrafts() {
        val draft = createdMission.copy(status = "Borrador", location = "POINT(-76.53 3.45)")
        coEvery { getMyDraftsUseCase() } returns Result.success(listOf(draft))
        coEvery { deleteMissionDraftUseCase(draft.id) } returns Result.success(Unit)
        val viewModel = newViewModel()

        viewModel.deleteDraft(draft.id)

        assertTrue(viewModel.uiState.value.drafts.isEmpty())
        assertNull(viewModel.uiState.value.deletingDraftId)
        coVerify(exactly = 1) { deleteMissionDraftUseCase(draft.id) }
    }

    @Test
    fun deleteFailureKeepsDraftAndShowsError() {
        val draft = createdMission.copy(status = "Borrador", location = "POINT(-76.53 3.45)")
        coEvery { getMyDraftsUseCase() } returns Result.success(listOf(draft))
        coEvery { deleteMissionDraftUseCase(draft.id) } returns Result.failure(IOException("offline"))
        val viewModel = newViewModel()

        viewModel.deleteDraft(draft.id)

        assertEquals(listOf(draft), viewModel.uiState.value.drafts)
        assertEquals(MissionError.NoConnection, viewModel.uiState.value.submissionError)
        assertNull(viewModel.uiState.value.deletingDraftId)
    }

    private fun newViewModel() =
        CreateMissionViewModel(
            createMissionUseCase,
            updateMissionDraftUseCase,
            getMyDraftsUseCase,
            deleteMissionDraftUseCase,
            validator,
        )

    @Test
    fun remoteDraftIsPersistedWithoutPhysicalLocation() {
        val viewModel = newViewModel()
        viewModel.onModalitySelected(MissionModality.REMOTA)
        viewModel.onTitleChange("Diseño de Afiche")
        viewModel.onDescriptionChange("Colaboración virtual de diseño")
        viewModel.onRequirementsChange("Software de diseño")
        viewModel.onMaxParticipantsChange("3")
        viewModel.onDateChange(LocalDate.of(2026, 11, 15))
        viewModel.onTimeChange(LocalTime.of(10, 0))
        val draftSlot = slot<com.groovycow.misionessecundarias.domain.model.CreateMissionDraft>()
        coEvery { createMissionUseCase(capture(draftSlot)) } returns Result.success(remoteMission)

        viewModel.saveDraft()

        assertEquals(MissionModality.REMOTA, draftSlot.captured.modality)
        assertEquals("", draftSlot.captured.meetingPoint)
        assertNull(draftSlot.captured.latitude)
        assertNull(draftSlot.captured.longitude)
        assertTrue(viewModel.uiState.value.fieldErrors.isEmpty())
        coVerify(exactly = 1) { createMissionUseCase(any()) }
    }

    @Test
    fun consensusDraftIsPersistedWithoutDateOrTime() {
        val viewModel = newViewModel()
        viewModel.onModalitySelected(MissionModality.CAMPO)
        viewModel.onTitleChange("Jornada por consensuar")
        viewModel.onDescriptionChange("Actividad a coordinar con los interesados")
        viewModel.onRequirementsChange("Guantes")
        viewModel.onMeetingPointChange("Parque Dog Cali")
        viewModel.onLatitudeChange("3.45")
        viewModel.onLongitudeChange("-76.53")
        viewModel.onMaxParticipantsChange("2")
        viewModel.onConsensusDateChange(true)
        val draftSlot = slot<com.groovycow.misionessecundarias.domain.model.CreateMissionDraft>()
        coEvery { createMissionUseCase(capture(draftSlot)) } returns
            Result.success(createdMission.copy(consensusDate = true, dateTime = null))

        viewModel.saveDraft()

        assertTrue(draftSlot.captured.consensusDate)
        assertNull(draftSlot.captured.date)
        assertNull(draftSlot.captured.time)
        assertTrue(viewModel.uiState.value.fieldErrors.isEmpty())
        coVerify(exactly = 1) { createMissionUseCase(any()) }
    }

    private fun CreateMissionViewModel.fillValidDraft() {
        onModalitySelected(MissionModality.CAMPO)
        onTitleChange("Siembra en Parque Dog")
        onDescriptionChange("Jornada de siembra comunitaria")
        onRequirementsChange("Guantes")
        onCategoryChange("")
        onMeetingPointChange("Parque Dog Cali")
        onLatitudeChange("3.45")
        onLongitudeChange("-76.53")
        onMaxParticipantsChange("2")
        onDateChange(LocalDate.of(2026, 11, 15))
        onTimeChange(LocalTime.of(10, 0))
    }

    private companion object {
        val createdMission =
            Mission(
                id = "mission-id",
                publisherId = "publisher-id",
                title = "Siembra en Parque Dog",
                description = "Jornada de siembra comunitaria",
                category = null,
                requirements = "Guantes",
                modality = "campo",
                dateTime = "2026-11-15T10:00:00-05:00",
                location = "0101000020E6100000",
                meetingPoint = "Parque Dog Cali",
                maxParticipants = 2,
                status = "Borrador",
                publisherProfile = null,
            )
        val remoteMission =
            Mission(
                id = "remote-mission-id",
                publisherId = "publisher-id",
                title = "Diseño de Afiche",
                description = "Colaboración virtual de diseño",
                category = null,
                requirements = "Software de diseño",
                modality = "remota",
                dateTime = "2026-11-15T10:00:00-05:00",
                location = null,
                meetingPoint = null,
                maxParticipants = 3,
                status = "Borrador",
                publisherProfile = null,
            )
    }
}
