package com.groovycow.misionessecundarias.domain.model

import java.time.LocalDate
import java.time.LocalTime

/**
 * Solicitud del publicador para cambiar la fecha programada de una misión (HU-033).
 *
 * @property missionId Misión propia que se quiere reprogramar.
 * @property date Nueva fecha propuesta.
 * @property time Nueva hora propuesta.
 * @property reason Motivo del cambio; obligatorio cuando se abre votación en el foro.
 */
data class MissionDateChange(
    val missionId: String,
    val date: LocalDate,
    val time: LocalTime,
    val reason: String,
)

/** Resultado de solicitar un cambio de fecha (HU-033). */
sealed interface MissionDateChangeResult {
    /** La misión no tenía participantes aceptados y la fecha se actualizó directamente. */
    data class DateUpdated(val mission: Mission) : MissionDateChangeResult

    /** La misión tenía participantes aceptados y se abrió una votación en el foro. */
    data class VoteOpened(val proposal: MissionForumProposal) : MissionDateChangeResult
}
