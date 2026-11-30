package com.groovycow.misionessecundarias.domain.model

private const val VISIBLE_SIGNALS = 5

/** Señales de progreso que un solucionador envía al publicador (HU-058 y HU-059). */
enum class ProgressSignalKind(
    /** Valor guardado en la columna `kind` de `mission_progress_signals`. */
    val databaseValue: String,
    /** Texto que completa el aviso, después del nombre de quien lo envía. */
    val description: String,
) {
    /** Se logró un avance en las tareas. */
    POSITIVE("positivo", "reportó un avance"),

    /** Surgió un retroceso o un impedimento. */
    NEGATIVE("negativo", "reportó un contratiempo"),
    ;

    companion object {
        /** Convierte el valor de base de datos; devuelve null si no se reconoce. */
        fun fromDatabaseValue(value: String): ProgressSignalKind? = entries.firstOrNull { it.databaseValue == value }
    }
}

/** Una señal enviada durante la misión. Es informativa: no cambia el progreso. */
data class ProgressSignal(
    val id: String,
    val solverId: String,
    val kind: ProgressSignalKind,
)

/** Aviso que se muestra en el panel; [isSetback] permite destacar los contratiempos. */
data class ProgressNotice(
    val text: String,
    val isSetback: Boolean,
)

/**
 * Avisos que ve el publicador, con el nickname de quien envió cada señal.
 *
 * @param signals Señales de la más nueva a la más antigua.
 * @return Como máximo las cinco más recientes de quienes siguen participando.
 */
fun progressMessages(
    signals: List<ProgressSignal>,
    participants: List<MissionApplicant>,
): List<ProgressNotice> {
    val names =
        participants.associate { applicant ->
            applicant.solverId to (applicant.profile.nickname?.takeIf(String::isNotBlank) ?: applicant.profile.fullName)
        }
    return signals
        .mapNotNull { signal ->
            names[signal.solverId]?.let { name ->
                ProgressNotice("$name ${signal.kind.description}", signal.kind == ProgressSignalKind.NEGATIVE)
            }
        }.take(VISIBLE_SIGNALS)
}
