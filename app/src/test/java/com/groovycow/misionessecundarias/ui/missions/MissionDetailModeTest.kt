package com.groovycow.misionessecundarias.ui.missions

import com.groovycow.misionessecundarias.ui.applications.ApplicationUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MissionDetailModeTest {
    private val visitor = ApplicationUiState(isCheckingOwnership = false)

    @Test
    fun noActionIsOfferedWhileOwnershipIsBeingChecked() {
        assertEquals(MissionDetailMode.CHECKING, missionDetailMode(ApplicationUiState(), "Publicada"))
    }

    @Test
    fun aVisitorCanApplyUntilTheApplicationIsSent() {
        assertEquals(MissionDetailMode.VISITOR, missionDetailMode(visitor, "Publicada"))
        assertEquals(MissionDetailMode.APPLICATION_SENT, missionDetailMode(visitor.copy(wasSubmitted = true), "Publicada"))
    }

    @Test
    fun anAcceptedSolverSeesTheAttendancePanel() {
        assertEquals(MissionDetailMode.ACCEPTED, missionDetailMode(visitor.copy(isAccepted = true), "En progreso"))
    }

    @Test
    fun thePublisherPublishesDraftsAndManagesTheRest() {
        val publisher = visitor.copy(isPublisher = true)

        assertEquals(MissionDetailMode.DRAFT, missionDetailMode(publisher, "Borrador"))
        assertEquals(MissionDetailMode.PUBLISHER, missionDetailMode(publisher, "Publicada"))
    }

    @Test
    fun theMeetingPointIsOnlyForAcceptedSolversAndThePublisher() {
        assertTrue(MissionDetailMode.ACCEPTED.revealsMeetingPoint)
        assertTrue(MissionDetailMode.PUBLISHER.revealsMeetingPoint)
        assertTrue(MissionDetailMode.DRAFT.revealsMeetingPoint)
        assertFalse(MissionDetailMode.VISITOR.revealsMeetingPoint)
        assertFalse(MissionDetailMode.APPLICATION_SENT.revealsMeetingPoint)
        assertFalse(MissionDetailMode.CHECKING.revealsMeetingPoint)
    }
}
