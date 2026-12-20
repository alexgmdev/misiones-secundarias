package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.model.MissionValidationException
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas de HU-038: cancelar una misión creada por el publicador. */
class CancelMissionUseCaseTest {
    private val missionRepository = mockk<MissionRepository>()
    private val useCase = CancelMissionUseCase(missionRepository)

    @Test
    fun cancelsPublishedMissionWithoutAcceptedParticipants() =
        runTest {
            coEvery { missionRepository.getMissionById("m1") } returns mission(status = "Publicada")
            coEvery { missionRepository.cancelMission("m1") } returns mission(status = "Cancelada")

            val result = useCase("m1")

            assertEquals("Cancelada", result.getOrNull()?.status)
            coVerify(exactly = 1) { missionRepository.cancelMission("m1") }
        }

    @Test
    fun cancelsAssignedMission() =
        runTest {
            coEvery { missionRepository.getMissionById("m1") } returns mission(status = "Asignada")
            coEvery { missionRepository.cancelMission("m1") } returns mission(status = "Cancelada")

            val result = useCase("m1")

            assertEquals("Cancelada", result.getOrNull()?.status)
            coVerify(exactly = 1) { missionRepository.cancelMission("m1") }
        }

    @Test
    fun keepsAlreadyCancelledMissionWithoutCallingRepositoryAgain() =
        runTest {
            val cancelled = mission(status = "Cancelada")
            coEvery { missionRepository.getMissionById("m1") } returns cancelled

            val result = useCase("m1")

            assertEquals(cancelled, result.getOrNull())
            coVerify(exactly = 0) { missionRepository.cancelMission(any()) }
        }

    @Test
    fun rejectsMissionInProgress() =
        runTest {
            coEvery { missionRepository.getMissionById("m1") } returns mission(status = "En progreso")

            val result = useCase("m1")

            assertEquals(MissionError.NotCancellable, result.errorOrNull())
            coVerify(exactly = 0) { missionRepository.cancelMission(any()) }
        }

    @Test
    fun rejectsCompletedMission() =
        runTest {
            coEvery { missionRepository.getMissionById("m1") } returns mission(status = "Completada")

            val result = useCase("m1")

            assertEquals(MissionError.NotCancellable, result.errorOrNull())
            coVerify(exactly = 0) { missionRepository.cancelMission(any()) }
        }

    @Test
    fun rejectsDraftMission() =
        runTest {
            coEvery { missionRepository.getMissionById("m1") } returns mission(status = "Borrador")

            val result = useCase("m1")

            assertEquals(MissionError.NotCancellable, result.errorOrNull())
            coVerify(exactly = 0) { missionRepository.cancelMission(any()) }
        }

    @Test
    fun failsWhenMissionDoesNotExist() =
        runTest {
            coEvery { missionRepository.getMissionById("m1") } returns null

            val result = useCase("m1")

            assertEquals(MissionError.NotFound, result.errorOrNull())
            coVerify(exactly = 0) { missionRepository.cancelMission(any()) }
        }

    @Test
    fun propagatesRepositoryFailure() =
        runTest {
            coEvery { missionRepository.getMissionById("m1") } returns mission(status = "Publicada")
            coEvery { missionRepository.cancelMission("m1") } throws IllegalStateException("sin permiso")

            val result = useCase("m1")

            assertTrue(result.isFailure)
        }

    private fun Result<Mission>.errorOrNull(): MissionError? = (exceptionOrNull() as? MissionValidationException)?.error

    private fun mission(status: String) =
        Mission(
            id = "m1",
            publisherId = "publisher-1",
            title = "Limpieza del río",
            description = "Recoger residuos",
            modality = "campo",
            dateTime = "2026-12-20T14:00:00Z",
            maxParticipants = 5,
            status = status,
        )
}
