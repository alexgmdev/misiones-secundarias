package com.groovycow.misionessecundarias.domain.model

/** Porcentaje de solucionadores que debe aprobar la rendición (HU-062). */
const val SURRENDER_APPROVAL_PERCENT = 70

private const val PERCENT_BASE = 100

/** Estado de una solicitud de rendición anticipada. */
enum class SurrenderStatus(
    /** Valor guardado en la columna `status` de `mission_surrender_requests`. */
    val databaseValue: String,
) {
    /** La votación está en curso. */
    OPEN("abierta"),

    /** El grupo aprobó terminar la misión. */
    APPROVED("aprobada"),

    /** El grupo no aprobó terminarla. */
    REJECTED("rechazada"),
    ;

    companion object {
        /** Convierte el valor de base de datos; devuelve null si no se reconoce. */
        fun fromDatabaseValue(value: String): SurrenderStatus? = entries.firstOrNull { it.databaseValue == value }
    }
}

/** Solicitud del publicador para terminar una misión antes de completarla. */
data class SurrenderRequest(
    val id: String,
    val status: SurrenderStatus,
    /** Votos a favor que puede ver quien consulta. */
    val approvals: Int = 0,
    /** Votos en contra que puede ver quien consulta. */
    val rejections: Int = 0,
    /** Voto de quien consulta, o null si no ha votado. */
    val myVote: Boolean? = null,
) {
    /** Indica si quien consulta todavía puede votar (HU-063). */
    val canVote: Boolean
        get() = status == SurrenderStatus.OPEN && myVote == null
}

/** Aprobaciones mínimas para alcanzar el 70% de [solvers], redondeando hacia arriba. */
fun requiredApprovals(solvers: Int): Int = (solvers * SURRENDER_APPROVAL_PERCENT + PERCENT_BASE - 1) / PERCENT_BASE
