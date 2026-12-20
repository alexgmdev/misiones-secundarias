package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.CreateMissionDraft
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionModality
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
import java.time.LocalDate
import java.time.LocalTime

class UpdateMissionDraftUseCaseTest {
    private lateinit var repository: MissionRepository
    private lateinit var useCase: UpdateMissionDraftUseCase

    @Before
    fun setUp() {
        repository = mockk()
        useCase = UpdateMissionDraftUseCase(repository)
    }

    @Test
    fun shouldReturnUpdatedMissionWhenRepositorySucceeds() =
        runTest {
            coEvery { repository.updateMissionDraft(mission.id, draft) } returns mission

            val result = useCase(mission.id, draft)

            assertTrue(result.isSuccess)
            assertEquals(mission, result.getOrNull())
            coVerify(exactly = 1) { repository.updateMissionDraft(mission.id, draft) }
        }

    @Test
    fun shouldReturnFailureWhenRepositoryThrows() =
        runTest {
            val exception = IllegalStateException("No se pudo actualizar")
            coEvery { repository.updateMissionDraft(mission.id, draft) } throws exception

            val result = useCase(mission.id, draft)

            assertSame(exception, result.exceptionOrNull())
        }

    @Test
    fun shouldRethrowCancellation() =
        runTest {
            val cancellation = CancellationException("cancelled")
            coEvery { repository.updateMissionDraft(mission.id, draft) } throws cancellation

            try {
                useCase(mission.id, draft)
                throw AssertionError("La cancelación debe propagarse")
            } catch (actual: CancellationException) {
                assertSame(cancellation, actual)
            }
        }

    private companion object {
        val draft =
            CreateMissionDraft(
                title = "Siembra",
                description = "Descripción",
                requirements = "Guantes",
                category = null,
                modality = MissionModality.CAMPO,
                date = LocalDate.of(2026, 11, 15),
                time = LocalTime.of(10, 0),
                meetingPoint = "Parque Dog Cali",
                latitude = 3.45,
                longitude = -76.53,
                maxParticipants = 2,
            )
        val mission =
            Mission(
                id = "mission-id",
                publisherId = "publisher-id",
                title = draft.title,
                description = draft.description,
                requirements = draft.requirements,
                modality = MissionModality.CAMPO.databaseValue,
                dateTime = "2026-11-15T10:00:00-05:00",
                location = "SRID=4326;POINT(-76.53 3.45)",
                meetingPoint = draft.meetingPoint,
                maxParticipants = draft.maxParticipants,
                status = "Borrador",
            )
    }
}
