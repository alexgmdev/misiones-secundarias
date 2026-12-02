package com.groovycow.misionessecundarias.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pruebas de HU-061: alertas nominadas del panel de ejecución. */
class ParticipantAlertsTest {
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

    private val participants = listOf(participant("s1", "ana"), participant("s2", null))

    private fun signal(
        id: String,
        solverId: String,
        createdAt: String,
        kind: ProgressSignalKind = ProgressSignalKind.POSITIVE,
    ) = ProgressSignal(id, solverId, kind, createdAt)

    @Test
    fun alertsShowLocalTimeNameAndSignalTypeFromNewestToOldest() {
        val signals =
            listOf(
                signal("1", "s1", "2026-11-30T15:05:00+00:00"),
                signal("2", "s2", "2026-11-30T15:20:00+00:00", ProgressSignalKind.NEGATIVE),
            )
        val moods = listOf(SolverMood("s1", isSatisfied = false, updatedAt = "2026-11-30T15:10:00+00:00"))

        val alerts = participantAlerts(signals, moods, participants)

        assertEquals(
            listOf(
                "10:20 · Nombre s2 reportó un contratiempo",
                "10:10 · ana no está conforme",
                "10:05 · ana reportó un avance",
            ),
            alerts.map { it.text },
        )
        assertEquals(listOf(true, true, false), alerts.map { it.isConcern })
    }

    @Test
    fun satisfiedSolversAndOutsidersProduceNoAlert() {
        val signals = listOf(signal("1", "fuera", "2026-11-30T15:05:00+00:00"))
        val moods =
            listOf(
                SolverMood("s1", isSatisfied = true, updatedAt = "2026-11-30T15:10:00+00:00"),
                SolverMood("fuera", isSatisfied = false, updatedAt = "2026-11-30T15:10:00+00:00"),
            )

        assertEquals(emptyList<ParticipantAlert>(), participantAlerts(signals, moods, participants))
    }

    @Test
    fun onlyRecentSignalsAreListedButDisagreementsAreNeverDropped() {
        val signals = (10..29).map { signal("$it", "s1", "2026-11-30T15:$it:00+00:00") }
        val moods = listOf(SolverMood("s2", isSatisfied = false, updatedAt = "2026-11-30T14:00:00+00:00"))

        val alerts = participantAlerts(signals, moods, participants)

        assertEquals(11, alerts.size)
        assertEquals("09:00 · Nombre s2 no está conforme", alerts.last().text)
    }

    @Test
    fun alertsWithoutTimeAreStillListed() {
        val moods = listOf(SolverMood("s1", isSatisfied = false))

        assertEquals(listOf("--:-- · ana no está conforme"), participantAlerts(emptyList(), moods, participants).map { it.text })
    }

    @Test
    fun aNewDisagreementHasADifferentKey() {
        fun keyAt(time: String) = participantAlerts(emptyList(), listOf(SolverMood("s1", false, time)), participants).single().key

        assert(keyAt("2026-11-30T15:00:00+00:00") != keyAt("2026-11-30T15:30:00+00:00"))
    }
}
