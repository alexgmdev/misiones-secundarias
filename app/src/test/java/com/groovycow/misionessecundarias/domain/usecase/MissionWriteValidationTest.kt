package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.ApplicantProfile
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionApplicant
import com.groovycow.misionessecundarias.domain.model.MissionDetailsUpdate
import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.model.MissionValidationException
import com.groovycow.misionessecundarias.domain.repository.ApplicationRepository
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock

class MissionWriteValidationTest {
    private val missions = mockk<MissionRepository>()
    private val applications = mockk<ApplicationRepository>()
    private val draft =
        Mission(
            id = "m",
            publisherId = "p",
            title = "Taller",
            description = "Actividad",
            requirements = "Agua",
            modality = "campo",
            maxParticipants = 2,
            status = "Borrador",
            location = "POINT(-76 3)",
            meetingPoint = "Parque",
            consensusDate = true,
        )

    @Test
    fun incompleteDraftsNeverReachPublication() {
        runTest {
            val publish = PublishMissionUseCase(missions, Clock.systemUTC())
            val invalid =
                listOf(
                    draft.copy(title = " "),
                    draft.copy(description = ""),
                    draft.copy(requirements = null),
                    draft.copy(requirements = " "),
                    draft.copy(maxParticipants = 1),
                    draft.copy(location = " "),
                    draft.copy(location = null),
                    draft.copy(meetingPoint = null),
                    draft.copy(meetingPoint = " "),
                    draft.copy(consensusDate = false, dateTime = null),
                )
            invalid.forEach {
                assertTrue(publish(it).exceptionOrNull() is MissionValidationException)
            }
            coVerify(exactly = 0) { missions.publishMission(any()) }
        }
    }

    @Test
    fun detailsTrimValuesAndDropOptionalBlankFields() {
        runTest {
            val update = UpdateMissionDetailsUseCase(missions, applications)
            val published = draft.copy(status = "Publicada")
            val details = MissionDetailsUpdate(" Taller ", " Descripción ", " Agua ", " ", " ")
            val applicant = MissionApplicant("a", "m", "s", "Postulado", "2026", ApplicantProfile("Ana"))
            coEvery { missions.getMissionById("m") } returns published
            coEvery { applications.getMissionApplicants("m") } returns listOf(applicant)
            coEvery { missions.updateMissionDetails(any(), any()) } returns published
            update("m", details).getOrThrow()
            update("m", details.copy(category = null, reward = null)).getOrThrow()
            coVerify(exactly = 2) { missions.updateMissionDetails("m", MissionDetailsUpdate("Taller", "Descripción", "Agua")) }
        }
    }

    @Test
    fun incompleteEditsFailBeforeLookup() {
        runTest {
            val update = UpdateMissionDetailsUseCase(missions, applications)
            val details = MissionDetailsUpdate("Taller", "Texto", "Agua")
            listOf(details.copy(title = ""), details.copy(description = " "), details.copy(requirements = " ")).forEach {
                val failure = update("m", it).exceptionOrNull() as MissionValidationException
                assertEquals(MissionError.InvalidDetails, failure.error)
            }
            coVerify(exactly = 0) { missions.getMissionById(any()) }
        }
    }
}
