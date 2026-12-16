package com.groovycow.misionessecundarias.ui.missions.live

import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.model.MissionLogbook
import com.groovycow.misionessecundarias.domain.model.MissionValidationException
import com.groovycow.misionessecundarias.domain.repository.LogbookRepository
import com.groovycow.misionessecundarias.domain.repository.MissionCompletionVerificationRepository
import com.groovycow.misionessecundarias.domain.usecase.LoadParticipantReflectionUseCase
import com.groovycow.misionessecundarias.domain.usecase.SaveMissionLogbookUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ReflectionLifecycleTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val log = mockk<LogbookRepository>()
    private val verification = mockk<MissionCompletionVerificationRepository>()
    private val vm = MissionLogbookViewModel(SaveMissionLogbookUseCase(log), LoadParticipantReflectionUseCase(verification, log))
    private val entry = MissionLogbook("e", "m", "u", "participante", "Relato")

    @Test
    fun loadingAnotherMissionResetsEntryAndDistinguishesVerificationError() {
        runTest {
            coEvery { verification.hasVerifiedParticipation("m") } returns true
            coEvery { log.getOwnParticipantLogbook("m") } returns entry
            vm.loadParticipantReflection("m")
            assertEquals(entry, vm.uiState.value.savedLogbook)
            assertTrue(vm.uiState.value.isParticipationVerified)
            coEvery { verification.hasVerifiedParticipation("other") } throws IOException()
            vm.loadParticipantReflection("other")
            assertNull(vm.uiState.value.savedLogbook)
            assertFalse(vm.uiState.value.isParticipationVerified)
            assertFalse(vm.uiState.value.isLoadingParticipantReflection)
            assertTrue(vm.uiState.value.hasParticipantLoadError)
        }
    }

    @Test
    fun participantBlankAndDuplicateEntriesDoNotWrite() {
        val gate = CompletableDeferred<MissionLogbook>()
        coEvery { log.saveParticipantLogbook("m", "Relato") } coAnswers { gate.await() }
        vm.saveParticipantLogbook("m")
        assertEquals(MissionError.LogbookEntryRequired, vm.uiState.value.error)
        vm.dismissError()
        assertNull(vm.uiState.value.error)
        vm.onEntryChanged(" Relato ")
        vm.saveParticipantLogbook("m")
        vm.saveParticipantLogbook("m")
        assertTrue(vm.uiState.value.isSaving)
        gate.complete(entry)
        vm.saveParticipantLogbook("m")
        assertEquals(entry, vm.uiState.value.savedLogbook)
        coVerify(exactly = 1) { log.saveParticipantLogbook(any(), any()) }
    }

    @Test
    fun failedSavePreservesTextAndReleasesSubmission() {
        vm.onEntryChanged("Relato")
        val failures =
            listOf(
                MissionValidationException(MissionError.SessionRequired) to MissionError.SessionRequired,
                IllegalStateException(IOException()) to MissionError.NoConnection,
                IllegalStateException() to MissionError.ServerError,
            )
        failures.forEach { (failure, expected) ->
            coEvery { log.saveParticipantLogbook("m", "Relato") } throws failure
            vm.saveParticipantLogbook("m")
            assertEquals(expected, vm.uiState.value.error)
            assertEquals("Relato", vm.uiState.value.entry)
            assertFalse(vm.uiState.value.isSaving)
            assertNull(vm.uiState.value.savedLogbook)
        }
    }
}
