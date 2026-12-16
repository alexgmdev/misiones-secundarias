package com.groovycow.misionessecundarias.ui.missions.create

import com.groovycow.misionessecundarias.domain.model.CapacityPolicy
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import com.groovycow.misionessecundarias.domain.usecase.CreateMissionUseCase
import com.groovycow.misionessecundarias.domain.usecase.DeleteMissionDraftUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyDraftsUseCase
import com.groovycow.misionessecundarias.domain.usecase.UpdateMissionDraftUseCase
import com.groovycow.misionessecundarias.domain.validation.MissionDraftValidator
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
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class DraftStateTransitionsTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repo = mockk<MissionRepository>()
    private val draft =
        Mission(
            id = "m",
            publisherId = "p",
            title = "Taller",
            description = "Descripción",
            requirements = "Agua",
            modality = "remota",
            maxParticipants = 3,
            status = "Borrador",
            consensusDate = true,
        )

    private fun newViewModel() =
        CreateMissionViewModel(
            CreateMissionUseCase(repo),
            UpdateMissionDraftUseCase(repo),
            GetMyDraftsUseCase(repo),
            DeleteMissionDraftUseCase(repo),
            MissionDraftValidator(Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC)),
        )

    @Test
    fun missingModalityPreventsPreviewAndSaving() {
        coEvery { repo.getMyDrafts() } throws IOException()
        val vm = newViewModel()
        assertFalse(vm.uiState.value.isLoadingDrafts)
        vm.onPreview()
        vm.saveDraft()
        assertNull(vm.uiState.value.previewDraft)
        coVerify(exactly = 0) { repo.createMission(any()) }
    }

    @Test
    fun draftSwitchRestoresOptionalFieldsAndResetsEditing() {
        coEvery { repo.getMyDrafts() } returns listOf(draft)
        val vm = newViewModel()
        vm.onDraftSelected(
            draft.copy(
                modality = "campo",
                category = "Arte",
                meetingPoint = "Parque",
                reward = "Agua",
                location = "POINT(-76.5 3.4)",
                dateTime = "2026-05-01T12:00:00Z",
                capacityPolicy = "lista_espera",
            ),
        )
        assertEquals("Arte", vm.uiState.value.category)
        assertEquals("Agua", vm.uiState.value.reward)
        assertEquals("Parque", vm.uiState.value.meetingPoint)
        assertEquals(CapacityPolicy.LISTA_ESPERA, vm.uiState.value.capacityPolicy)
        vm.onDraftSelected(draft.copy(modality = "desconocida", capacityPolicy = "otra", requirements = null))
        assertNull(vm.uiState.value.modality)
        assertEquals("", vm.uiState.value.requirements)
        assertEquals(CapacityPolicy.CERRAR, vm.uiState.value.capacityPolicy)
        vm.onChangeModality()
        assertNull(vm.uiState.value.editingDraftId)
        vm.reset()
        assertEquals(listOf(draft), vm.uiState.value.drafts)
    }

    @Test
    fun savedOrPendingDraftIgnoresEditsAndRepeatedSave() {
        val gate = CompletableDeferred<Mission>()
        coEvery { repo.getMyDrafts() } returns listOf(draft)
        coEvery { repo.updateMissionDraft("m", any()) } coAnswers { gate.await() }
        val vm = newViewModel()
        vm.onDraftSelected(draft)
        vm.onConsensusDateChange(false)
        vm.onConsensusDateChange(true)
        vm.onPreview()
        assertNotNull(vm.uiState.value.previewDraft)
        vm.onBackToEdit()
        vm.saveDraft()
        assertTrue(vm.uiState.value.isSaving)
        vm.onDraftSelected(draft.copy(id = "other"))
        assertEquals("m", vm.uiState.value.editingDraftId)
        repeat(2) {
            vm.onTitleChange("Cambio")
            vm.onConsensusDateChange(false)
            vm.onPreview()
            vm.saveDraft()
            assertNull(vm.uiState.value.previewDraft)
            assertTrue(vm.uiState.value.consensusDate)
            assertEquals("Taller", vm.uiState.value.title)
            if (it == 0) gate.complete(draft)
        }
        assertEquals(draft, vm.uiState.value.savedMission)
        coVerify(exactly = 1) { repo.updateMissionDraft("m", any()) }
    }

    @Test
    fun deletingAnotherDraftPreservesCurrentSelectionAndPreventsRaces() {
        val gate = CompletableDeferred<Unit>()
        coEvery { repo.getMyDrafts() } returns listOf(draft, draft.copy(id = "other"))
        coEvery { repo.deleteMissionDraft("other") } coAnswers { gate.await() }
        coEvery { repo.deleteMissionDraft("m") } returns Unit
        val vm = newViewModel()
        vm.onDraftSelected(draft)
        vm.deleteDraft("other")
        vm.deleteDraft("m")
        assertEquals("other", vm.uiState.value.deletingDraftId)
        gate.complete(Unit)
        assertEquals("m", vm.uiState.value.editingDraftId)
        assertEquals(listOf(draft), vm.uiState.value.drafts)
        vm.deleteDraft("m")
        assertNull(vm.uiState.value.editingDraftId)
        assertTrue(vm.uiState.value.drafts.isEmpty())
        coVerify(exactly = 1) { repo.deleteMissionDraft("m") }
    }
}
