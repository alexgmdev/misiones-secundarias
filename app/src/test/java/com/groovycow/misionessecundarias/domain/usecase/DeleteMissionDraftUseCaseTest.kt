package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DeleteMissionDraftUseCaseTest {
    private lateinit var repository: MissionRepository
    private lateinit var useCase: DeleteMissionDraftUseCase

    @Before
    fun setUp() {
        repository = mockk()
        useCase = DeleteMissionDraftUseCase(repository)
    }

    @Test
    fun shouldDeleteDraftWhenRepositorySucceeds() =
        runTest {
            coEvery { repository.deleteMissionDraft("mission-id") } returns Unit

            val result = useCase("mission-id")

            assertTrue(result.isSuccess)
            coVerify(exactly = 1) { repository.deleteMissionDraft("mission-id") }
        }

    @Test
    fun shouldReturnFailureWhenRepositoryThrows() =
        runTest {
            val exception = IllegalStateException("No se pudo eliminar")
            coEvery { repository.deleteMissionDraft("mission-id") } throws exception

            val result = useCase("mission-id")

            assertSame(exception, result.exceptionOrNull())
        }

    @Test
    fun shouldRethrowCancellation() =
        runTest {
            val cancellation = CancellationException("cancelled")
            coEvery { repository.deleteMissionDraft("mission-id") } throws cancellation

            try {
                useCase("mission-id")
                throw AssertionError("La cancelación debe propagarse")
            } catch (actual: CancellationException) {
                assertSame(cancellation, actual)
            }
        }
}
