package com.groovycow.misionessecundarias.domain.model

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
    /** Momento del envío en formato ISO-8601. */
    val createdAt: String? = null,
)
