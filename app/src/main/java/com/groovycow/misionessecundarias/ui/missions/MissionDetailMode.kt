package com.groovycow.misionessecundarias.ui.missions

import com.groovycow.misionessecundarias.ui.applications.ApplicationUiState

/**
 * Papel del usuario frente a la misión que está viendo; decide la acción del pie.
 *
 * @property revealsMeetingPoint Indica si puede ver el punto de encuentro.
 */
enum class MissionDetailMode(val revealsMeetingPoint: Boolean) {
    CHECKING(false),
    VISITOR(false),
    APPLICATION_SENT(false),
    ACCEPTED(true),
    PUBLISHER(true),
    DRAFT(true),
}

/** Determina el modo del detalle a partir de la postulación y el estado de la misión. */
fun missionDetailMode(
    state: ApplicationUiState,
    missionStatus: String,
): MissionDetailMode =
    when {
        state.isAccepted -> MissionDetailMode.ACCEPTED
        state.isPublisher && missionStatus == "Borrador" -> MissionDetailMode.DRAFT
        state.isPublisher -> MissionDetailMode.PUBLISHER
        state.isCheckingOwnership -> MissionDetailMode.CHECKING
        state.wasSubmitted -> MissionDetailMode.APPLICATION_SENT
        else -> MissionDetailMode.VISITOR
    }
