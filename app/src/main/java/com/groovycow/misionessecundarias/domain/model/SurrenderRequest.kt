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
)

/** Aprobaciones mínimas para alcanzar el 70% de [solvers], redondeando hacia arriba. */
fun requiredApprovals(solvers: Int): Int = (solvers * SURRENDER_APPROVAL_PERCENT + PERCENT_BASE - 1) / PERCENT_BASE
