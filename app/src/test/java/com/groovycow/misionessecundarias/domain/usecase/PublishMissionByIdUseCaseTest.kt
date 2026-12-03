package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PublishMissionByIdUseCaseTest {
    private lateinit var repository: MissionRepository
    private lateinit var publishMissionUseCase: PublishMissionUseCase
    private lateinit var useCase: PublishMissionByIdUseCase

    @Before
    fun setUp() {
        repository = mockk()
        publishMissionUseCase = mockk()
        useCase = PublishMissionByIdUseCase(repository, publishMissionUseCase)
    }

    @Test
    fun shouldPublishMissionFoundById() =
        runTest {
            val published = draft.copy(status = "Publicada")
            coEvery { repository.getMissionById(draft.id) } returns draft
            coEvery { publishMissionUseCase(draft) } returns Result.success(published)

            val result = useCase(draft.id)

            assertTrue(result.isSuccess)
            assertEquals(published, result.getOrNull())
            coVerify(exactly = 1) { publishMissionUseCase(draft) }
        }

    @Test
    fun shouldFailWhenMissionDoesNotExist() =
        runTest {
            coEvery { repository.getMissionById(draft.id) } returns null

            val result = useCase(draft.id)

            assertTrue(result.isFailure)
            coVerify(exactly = 0) { publishMissionUseCase(any()) }
        }

    @Test
    fun shouldReturnRepositoryFailureWhenLookupThrows() =
        runTest {
            val exception = IllegalStateException("sin conexión")
            coEvery { repository.getMissionById(draft.id) } throws exception

            val result = useCase(draft.id)

            assertSame(exception, result.exceptionOrNull())
        }

    @Test
    fun shouldRethrowCancellation() =
        runTest {
            val cancellation = CancellationException("cancelled")
            coEvery { repository.getMissionById(draft.id) } throws cancellation

            try {
                useCase(draft.id)
                throw AssertionError("La cancelación debe propagarse")
            } catch (actual: CancellationException) {
                assertSame(cancellation, actual)
            }
        }

    private companion object {
        val draft =
            Mission(
                id = "mission-id",
                publisherId = "publisher-id",
                title = "Siembra",
                description = "Descripción",
                requirements = "Guantes",
                modality = "campo",
                dateTime = "2026-11-15T10:00:00-05:00",
                location = "SRID=4326;POINT(-76.53 3.45)",
                meetingPoint = "Parque Dog Cali",
                maxParticipants = 2,
                status = "Borrador",
            )
    }
}
