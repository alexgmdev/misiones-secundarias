package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.PostMissionSummary
import com.groovycow.misionessecundarias.domain.repository.MissionCompletionVerificationRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import java.io.IOException

class GetPostMissionSummaryUseCaseTest {
    private val repository = mockk<MissionCompletionVerificationRepository>()
    private val useCase = GetPostMissionSummaryUseCase(repository)

    @Test
    fun loadsTheSummaryOfTheSelectedMissionWithoutAskingForACode() =
        runTest {
            val summary = PostMissionSummary("Recuperar el parque", 8_100L)
            coEvery { repository.getPostMissionSummary("mission") } returns summary

            assertEquals(summary, useCase("mission").getOrThrow())
            coVerify(exactly = 0) { repository.verifyParticipation(any(), any()) }
        }

    @Test
    fun preservesTheDifferenceBetweenMissingTimeAndNoAccess() =
        runTest {
            val noTime = PostMissionSummary("Misión histórica")
            coEvery { repository.getPostMissionSummary("historic") } returns noTime
            coEvery { repository.getPostMissionSummary("denied") } returns null

            assertEquals(noTime, useCase("historic").getOrThrow())
            assertNull(useCase("denied").getOrThrow())
        }

    @Test
    fun exposesRequestFailureForRetry() =
        runTest {
            val failure = IOException()
            coEvery { repository.getPostMissionSummary("mission") } throws failure

            assertSame(failure, useCase("mission").exceptionOrNull())
        }
}
