package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.ApplicantProfile
import com.groovycow.misionessecundarias.domain.model.MissionApplicant
import com.groovycow.misionessecundarias.domain.model.SolverMood
import com.groovycow.misionessecundarias.domain.model.dissatisfiedNames
import com.groovycow.misionessecundarias.domain.model.moodPercent
import com.groovycow.misionessecundarias.domain.repository.MoodRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas de HU-057: estado de ánimo del solucionador. */
class MoodUseCasesTest {
    private val repository = mockk<MoodRepository>()

    private fun participant(
        solverId: String,
        nickname: String?,
    ) = MissionApplicant(
        id = "a-$solverId",
        missionId = "m1",
        solverId = solverId,
        status = "Aceptado",
        appliedAt = "2026-11-30T10:00:00Z",
        profile = ApplicantProfile(fullName = "Nombre $solverId", nickname = nickname),
    )

    @Test
    fun alertsNameOnlyDissatisfiedParticipantsByNickname() {
        val participants = listOf(participant("s1", "ana"), participant("s2", "luis"), participant("s3", null))
        val moods =
            listOf(
                SolverMood("s1", isSatisfied = false),
                SolverMood("s2", isSatisfied = true),
                SolverMood("s3", isSatisfied = false),
                SolverMood("fuera", isSatisfied = false),
            )

        assertEquals(listOf("ana", "Nombre s3"), dissatisfiedNames(moods, participants))
    }

    @Test
    fun percentCountsSatisfiedParticipants() {
        val participants = listOf(participant("s1", "ana"), participant("s2", "luis"), participant("s3", null))
        val moods = listOf(SolverMood("s1", isSatisfied = false), SolverMood("s2", isSatisfied = true))

        assertEquals(67, moodPercent(moods, participants))
    }

    @Test
    fun percentIsFullWhenNobodyHasAnswered() {
        assertEquals(100, moodPercent(emptyList(), listOf(participant("s1", "ana"))))
    }

    @Test
    fun percentIsZeroWhenEveryoneIsDissatisfied() {
        val moods = listOf(SolverMood("s1", isSatisfied = false))

        assertEquals(0, moodPercent(moods, listOf(participant("s1", "ana"))))
    }

    @Test
    fun percentIgnoresMoodsOfPeopleWhoNoLongerParticipate() {
        val moods = listOf(SolverMood("fuera", isSatisfied = false))

        assertEquals(100, moodPercent(moods, listOf(participant("s1", "ana"))))
    }

    @Test
    fun thereIsNoPercentWithoutParticipants() {
        assertNull(moodPercent(emptyList(), emptyList()))
    }

    @Test
    fun solverWithoutRecordIsSatisfied() =
        runTest {
            coEvery { repository.getMyMood("m1") } returns null

            assertEquals(true, GetMyMoodUseCase(repository)("m1").getOrThrow())
        }

    @Test
    fun savingTheMoodUsesTheRepository() =
        runTest {
            coEvery { repository.setMyMood("m1", false) } returns Unit

            assertTrue(SetMyMoodUseCase(repository)("m1", false).isSuccess)
            coVerify(exactly = 1) { repository.setMyMood("m1", false) }
        }

    @Test
    fun repositoryFailuresAreReturnedAsResult() =
        runTest {
            coEvery { repository.getMoods("m1") } throws IllegalStateException("sin red")

            assertTrue(GetMissionMoodsUseCase(repository)("m1").isFailure)
        }
}
