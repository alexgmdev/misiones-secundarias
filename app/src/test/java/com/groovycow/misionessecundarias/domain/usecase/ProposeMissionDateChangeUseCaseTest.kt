package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.ApplicantProfile
import com.groovycow.misionessecundarias.domain.model.CreateForumProposal
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionApplicant
import com.groovycow.misionessecundarias.domain.model.MissionDateChange
import com.groovycow.misionessecundarias.domain.model.MissionDateChangeResult
import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.model.MissionForumProposal
import com.groovycow.misionessecundarias.domain.model.MissionValidationException
import com.groovycow.misionessecundarias.domain.repository.ApplicationRepository
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import com.groovycow.misionessecundarias.domain.validation.MissionDateTime
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Pruebas de HU-033: cambio de fecha con votación en el foro. */
class ProposeMissionDateChangeUseCaseTest {
    private val missionRepository = mockk<MissionRepository>()
    private val applicationRepository = mockk<ApplicationRepository>()
    private val createProposal = mockk<CreateMissionForumProposalUseCase>()
    private val clock = Clock.fixed(Instant.parse("2026-11-10T15:00:00Z"), ZoneId.of("America/Bogota"))
    private val useCase =
        ProposeMissionDateChangeUseCase(
            missionRepository = missionRepository,
            applicationRepository = applicationRepository,
            createProposal = createProposal,
            clock = clock,
        )

    private val change =
        MissionDateChange(
            missionId = "m1",
            date = LocalDate.of(2026, 11, 20),
            time = LocalTime.of(16, 0),
            reason = "Clima adverso",
        )

    @Test
    fun opensVoteWhenThereAreAcceptedParticipants() =
        runTest {
            val proposalSlot = slot<CreateForumProposal>()
            coEvery { missionRepository.getMissionById("m1") } returns mission()
            coEvery { applicationRepository.getMissionApplicants("m1") } returns listOf(applicant("Aceptado"))
            coEvery { createProposal(capture(proposalSlot)) } returns proposal()

            val result = useCase(change)

            assertTrue(result.getOrThrow() is MissionDateChangeResult.VoteOpened)
            assertEquals("m1", proposalSlot.captured.missionId)
            assertEquals("Cambio de fecha: 20/11/2026 16:00", proposalSlot.captured.title)
            assertTrue(proposalSlot.captured.description.contains("Clima adverso"))
            assertTrue(proposalSlot.captured.description.contains("20/11/2026 16:00"))
            assertEquals("Nueva fecha: 20/11/2026 16:00", proposalSlot.captured.optionFor)
            assertEquals("Mantener: 15/11/2026 10:00", proposalSlot.captured.optionAgainst)
            coVerify(exactly = 0) { missionRepository.updateMissionDate(any(), any()) }
        }

    @Test
    fun updatesDateDirectlyWithoutAcceptedParticipants() =
        runTest {
            val expectedDateTime = MissionDateTime.toIsoOffset(change.date, change.time)
            val updated = mission().copy(dateTime = expectedDateTime)
            val dateTimeSlot = slot<String>()
            coEvery { missionRepository.getMissionById("m1") } returns mission()
            coEvery { applicationRepository.getMissionApplicants("m1") } returns listOf(applicant("Postulado"))
            coEvery { missionRepository.updateMissionDate("m1", capture(dateTimeSlot)) } returns updated

            val result = useCase(change)

            assertEquals(MissionDateChangeResult.DateUpdated(updated), result.getOrThrow())
            assertEquals(expectedDateTime, dateTimeSlot.captured)
            coVerify(exactly = 0) { createProposal(any()) }
        }

    @Test
    fun usesConsensusLabelWhenMissionHasNoDate() =
        runTest {
            val proposalSlot = slot<CreateForumProposal>()
            coEvery { missionRepository.getMissionById("m1") } returns
                mission(dateTime = null, consensusDate = true)
            coEvery { applicationRepository.getMissionApplicants("m1") } returns listOf(applicant("Aceptado"))
            coEvery { createProposal(capture(proposalSlot)) } returns proposal()

            useCase(change)

            assertEquals("Mantener: Por consensuar en foro", proposalSlot.captured.optionAgainst)
        }

    @Test
    fun requiresReasonWhenVoting() =
        runTest {
            coEvery { missionRepository.getMissionById("m1") } returns mission()
            coEvery { applicationRepository.getMissionApplicants("m1") } returns listOf(applicant("Aceptado"))

            val result = useCase(change.copy(reason = "  "))

            assertEquals(MissionError.ReasonRequired, result.errorOrNull())
            coVerify(exactly = 0) { createProposal(any()) }
        }

    @Test
    fun rejectsTooLongReason() =
        runTest {
            coEvery { missionRepository.getMissionById("m1") } returns mission()
            coEvery { applicationRepository.getMissionApplicants("m1") } returns listOf(applicant("Aceptado"))

            val result = useCase(change.copy(reason = "a".repeat(701)))

            assertEquals(MissionError.ReasonTooLong, result.errorOrNull())
            coVerify(exactly = 0) { createProposal(any()) }
        }

    @Test
    fun rejectsPastDate() =
        runTest {
            val result = useCase(change.copy(date = LocalDate.of(2026, 11, 9)))

            assertEquals(MissionError.DateInPast, result.errorOrNull())
            coVerify(exactly = 0) { missionRepository.getMissionById(any()) }
        }

    @Test
    fun rejectsUnchangedDate() =
        runTest {
            coEvery { missionRepository.getMissionById("m1") } returns mission()
            coEvery { applicationRepository.getMissionApplicants("m1") } returns emptyList()

            val result =
                useCase(
                    change.copy(
                        date = LocalDate.of(2026, 11, 15),
                        time = LocalTime.of(10, 0),
                    ),
                )

            assertEquals(MissionError.DateUnchanged, result.errorOrNull())
            coVerify(exactly = 0) { missionRepository.updateMissionDate(any(), any()) }
        }

    @Test
    fun rejectsMissionThatIsNotPublished() =
        runTest {
            coEvery { missionRepository.getMissionById("m1") } returns mission(status = "Borrador")

            val result = useCase(change)

            assertEquals(MissionError.NotEditable, result.errorOrNull())
            coVerify(exactly = 0) { missionRepository.updateMissionDate(any(), any()) }
        }

    @Test
    fun rejectsMissingMission() =
        runTest {
            coEvery { missionRepository.getMissionById("m1") } returns null

            val result = useCase(change)

            assertEquals(MissionError.NotFound, result.errorOrNull())
        }

    @Test
    fun rejectsBlankMissionId() =
        runTest {
            val result = useCase(change.copy(missionId = " "))

            assertEquals(MissionError.NotFound, result.errorOrNull())
            coVerify(exactly = 0) { missionRepository.getMissionById(any()) }
        }

    @Test
    fun propagatesProposalFailure() =
        runTest {
            coEvery { missionRepository.getMissionById("m1") } returns mission()
            coEvery { applicationRepository.getMissionApplicants("m1") } returns listOf(applicant("Aceptado"))
            coEvery { createProposal(any()) } throws IllegalStateException("db")

            val result = useCase(change)

            try {
                result.getOrThrow()
                fail("Se esperaba una excepción del repositorio")
            } catch (exception: IllegalStateException) {
                assertEquals("db", exception.message)
            }
        }

    private fun mission(
        status: String = "Publicada",
        dateTime: String? = "2026-11-15T10:00:00-05:00",
        consensusDate: Boolean = false,
    ) = Mission(
        id = "m1",
        publisherId = "p1",
        title = "Siembra",
        description = "Jornada",
        category = null,
        requirements = "Guantes",
        modality = "campo",
        dateTime = dateTime,
        location = "0101000020E6100000",
        meetingPoint = "Parque Dog Cali",
        maxParticipants = 2,
        status = status,
        consensusDate = consensusDate,
    )

    private fun applicant(status: String) =
        MissionApplicant(
            id = "a-$status",
            missionId = "m1",
            solverId = "s1",
            status = status,
            appliedAt = "2026-11-10T10:00:00Z",
            profile = ApplicantProfile(fullName = "Solucionador"),
        )

    private fun proposal() =
        MissionForumProposal(
            id = "pr1",
            missionId = "m1",
            authorId = "p1",
            title = "Cambio de fecha de la misión",
            description = "El publicador propone cambiar la fecha de la misión.",
            optionFor = "Nueva fecha: 20/11/2026 16:00",
            optionAgainst = "Mantener: 15/11/2026 10:00",
            createdAt = "2026-11-10T10:00:00Z",
        )

    private fun Result<MissionDateChangeResult>.errorOrNull(): MissionError? = (exceptionOrNull() as? MissionValidationException)?.error
}
