package com.groovycow.misionessecundarias.domain.model

import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val VISIBLE_SIGNALS = 10
private const val UNKNOWN_TIME = "--:--"
private val ALERT_ZONE = ZoneId.of("America/Bogota")
private val ALERT_TIME = DateTimeFormatter.ofPattern("HH:mm")

/** Alerta que el publicador ve en el panel de ejecución (HU-061). */
data class ParticipantAlert(
    /** Identifica la alerta para saber si ya se había mostrado. */
    val key: String,
    /** Hora, nickname y tipo de señal. */
    val text: String,
    /** Indica si conviene atenderla: un contratiempo o una disconformidad. */
    val isConcern: Boolean,
)

/**
 * Alertas de quienes participan, de la más nueva a la más antigua y con la hora de Cali.
 *
 * Incluye las diez señales de progreso más recientes y todas las disconformidades vigentes.
 */
fun participantAlerts(
    signals: List<ProgressSignal>,
    moods: List<SolverMood>,
    participants: List<MissionApplicant>,
): List<ParticipantAlert> {
    val names = participants.associate { it.solverId to it.displayName() }

    fun alert(
        key: String,
        solverId: String,
        sentAt: String?,
        description: String,
        isConcern: Boolean,
    ): Pair<OffsetDateTime?, ParticipantAlert>? {
        val name = names[solverId] ?: return null
        val moment = sentAt?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() }
        val time = moment?.atZoneSameInstant(ALERT_ZONE)?.format(ALERT_TIME) ?: UNKNOWN_TIME
        return moment to ParticipantAlert(key, "$time · $name $description", isConcern)
    }

    val progress =
        signals
            .mapNotNull {
                val isSetback = it.kind == ProgressSignalKind.NEGATIVE
                alert(it.id, it.solverId, it.createdAt, it.kind.description, isSetback)
            }.sortedByDescending { it.first?.toInstant() }
            .take(VISIBLE_SIGNALS)
    val disagreements =
        moods
            .filterNot { it.isSatisfied }
            .mapNotNull {
                alert("animo-${it.solverId}-${it.updatedAt}", it.solverId, it.updatedAt, "no está conforme", true)
            }
    return (progress + disagreements)
        .sortedByDescending { it.first?.toInstant() }
        .map { it.second }
}
