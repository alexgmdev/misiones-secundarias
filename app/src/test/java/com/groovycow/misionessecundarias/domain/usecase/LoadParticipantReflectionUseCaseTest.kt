package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.MissionLogbook
import com.groovycow.misionessecundarias.domain.repository.LogbookRepository
import com.groovycow.misionessecundarias.domain.repository.MissionCompletionVerificationRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class LoadParticipantReflectionUseCaseTest {
    private val verificationRepository = mockk<MissionCompletionVerificationRepository>()
    private val logbookRepository = mockk<LogbookRepository>()
    private val useCase = LoadParticipantReflectionUseCase(verificationRepository, logbookRepository)

    @Test
    fun unverifiedParticipationDoesNotReadTheLogbook() =
        runTest {
            coEvery { verificationRepository.hasVerifiedParticipation("m1") } returns false

            val result = useCase("m1")

            assertFalse(result.isVerified)
            assertNull(result.entry)
            coVerify(exactly = 0) { logbookRepository.getOwnParticipantLogbook(any()) }
        }

    @Test
    fun verifiedParticipationCanHaveNoReflection() =
        runTest {
            coEvery { verificationRepository.hasVerifiedParticipation("m1") } returns true
            coEvery { logbookRepository.getOwnParticipantLogbook("m1") } returns null

            val result = useCase("m1")

            assertTrue(result.isVerified)
            assertNull(result.entry)
        }

    @Test
    fun aReflectionReadFailureKeepsTheVerifiedParticipation() =
        runTest {
            coEvery { verificationRepository.hasVerifiedParticipation("m1") } returns true
            coEvery { logbookRepository.getOwnParticipantLogbook("m1") } throws IOException()

            val result = useCase("m1")

            assertTrue(result.isVerified)
            assertTrue(result.hasEntryLoadError)
            assertNull(result.entry)
        }

    @Test
    fun reopeningReturnsTheExistingReflectionWithoutValidatingACode() =
        runTest {
            val reflection = MissionLogbook("entry", "m2", "solver", "participante", "Mi experiencia")
            coEvery { verificationRepository.hasVerifiedParticipation("m2") } returns true
            coEvery { logbookRepository.getOwnParticipantLogbook("m2") } returns reflection

            val result = useCase("m2")

            assertEquals(ParticipantReflection(true, reflection), result)
            coVerify(exactly = 0) { verificationRepository.verifyParticipation(any(), any()) }
        }
}
