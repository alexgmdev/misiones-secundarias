package com.groovycow.misionessecundarias.ui.missions

import com.groovycow.misionessecundarias.domain.model.ApplicantProfile
import com.groovycow.misionessecundarias.domain.model.MissionApplicant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApplicantsBoardTest {
    private val applicants =
        listOf(applicant("a", "Aceptado"), applicant("b", "Postulado"), applicant("c", "Rechazado"), applicant("d", "Cancelado"))

    @Test
    fun applicantsAreSplitIntoTabs() {
        val board = ApplicantsBoard(applicants, maxParticipants = 2, missionStatus = "Publicada")

        assertEquals(listOf("b"), board.inTab(ApplicantTab.PENDING).map { it.id })
        assertEquals(listOf("a"), board.inTab(ApplicantTab.TEAM).map { it.id })
        assertEquals(listOf("c", "d"), board.inTab(ApplicantTab.REJECTED).map { it.id })
    }

    @Test
    fun openMissionsStartInPendingAndTheRestInTheTeam() {
        assertEquals(ApplicantTab.PENDING, ApplicantTab.initialFor("Publicada"))
        assertEquals(ApplicantTab.PENDING, ApplicantTab.initialFor("Asignada"))
        assertEquals(ApplicantTab.TEAM, ApplicantTab.initialFor("En progreso"))
        assertEquals(ApplicantTab.TEAM, ApplicantTab.initialFor("Completada"))
    }

    @Test
    fun aPublishedMissionWithRoomAllowsBothDecisions() {
        val board = ApplicantsBoard(applicants, maxParticipants = 2, missionStatus = "Publicada")

        assertEquals(1, board.acceptedCount)
        assertTrue(board.showsDecisions)
        assertTrue(board.canAccept)
    }

    @Test
    fun aFullMissionOnlyAllowsRejecting() {
        val board = ApplicantsBoard(applicants, maxParticipants = 1, missionStatus = "Publicada")

        assertTrue(board.isFull)
        assertTrue(board.showsDecisions)
        assertFalse(board.canAccept)
    }

    @Test
    fun anAssignedMissionOnlyAllowsRejecting() {
        val board = ApplicantsBoard(applicants, maxParticipants = 3, missionStatus = "Asignada")

        assertTrue(board.showsDecisions)
        assertFalse(board.canAccept)
    }

    @Test
    fun startedOrClosedMissionsOfferNoDecisions() {
        listOf("En progreso", "Completada", "Cancelada").forEach { status ->
            assertFalse(ApplicantsBoard(applicants, maxParticipants = 3, missionStatus = status).showsDecisions)
        }
    }

    @Test
    fun theApplicationDateIsShownInCaliTime() {
        assertEquals("4 de diciembre a las 20:30", formatAppliedAt("2026-12-05T01:30:00Z"))
        assertEquals("sin fecha", formatAppliedAt("sin fecha"))
    }

    private fun applicant(
        id: String,
        status: String,
    ) = MissionApplicant(
        id = id,
        missionId = "m",
        solverId = "s-$id",
        status = status,
        appliedAt = "2026-12-04T14:00:00Z",
        profile = ApplicantProfile(fullName = "Persona $id"),
    )
}
