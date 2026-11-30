package com.groovycow.misionessecundarias.domain.model

import kotlin.math.roundToInt

private const val FULL_PERCENT = 100.0

/** Estado de ánimo reportado por un solucionador en una misión en curso (HU-057). */
data class SolverMood(
    val solverId: String,
    val isSatisfied: Boolean,
)

/**
 * Nombres de los participantes que reportaron disconformidad.
 *
 * @return El nickname de cada uno, o su nombre si no tiene; ignora a quien ya no participa.
 */
fun dissatisfiedNames(
    moods: List<SolverMood>,
    participants: List<MissionApplicant>,
): List<String> {
    val unhappy = moods.filterNot { it.isSatisfied }.map { it.solverId }.toSet()
    return participants
        .filter { it.solverId in unhappy }
        .map { it.profile.nickname?.takeIf(String::isNotBlank) ?: it.profile.fullName }
}

/**
 * Porcentaje de participantes conformes con la misión (HU-052); sin respuesta cuenta como conforme.
 *
 * @return Un valor de 0 a 100, o null si no hay participantes.
 */
fun moodPercent(
    moods: List<SolverMood>,
    participants: List<MissionApplicant>,
): Int? {
    if (participants.isEmpty()) return null
    val satisfied = participants.size - dissatisfiedNames(moods, participants).size
    return (satisfied * FULL_PERCENT / participants.size).roundToInt()
}
