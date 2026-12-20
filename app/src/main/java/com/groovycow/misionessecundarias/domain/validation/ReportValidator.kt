package com.groovycow.misionessecundarias.domain.validation

import com.groovycow.misionessecundarias.domain.model.ReportReason

/**
 * Errores de validación de un reporte, con el mensaje en español que ve el usuario.
 *
 * @property message Texto para la interfaz.
 */
enum class ReportFieldError(val message: String) {
    /** No se eligió un motivo. */
    ReasonRequired("Selecciona un motivo"),

    /** "Otro" con menos de 10 caracteres de descripción. */
    DetailsTooShort("Describe el motivo (mínimo 10 caracteres)"),

    /** La descripción supera los 500 caracteres. */
    DetailsTooLong("La descripción no puede superar 500 caracteres"),
}

/** Valida un reporte antes de enviarlo; la misma regla se repite en el RPC del servidor. */
class ReportValidator {
    /**
     * @param reason Motivo elegido o `null` si no se eligió.
     * @param details Descripción digitada (se recortan los espacios de los extremos).
     * @return El primer error encontrado o `null` si el reporte es válido.
     */
    fun validate(
        reason: ReportReason?,
        details: String,
    ): ReportFieldError? {
        val trimmed = details.trim()
        return when {
            reason == null -> ReportFieldError.ReasonRequired
            trimmed.length > MAX_DETAILS -> ReportFieldError.DetailsTooLong
            reason.isOther && trimmed.length < MIN_OTHER_DETAILS -> ReportFieldError.DetailsTooShort
            else -> null
        }
    }

    companion object {
        /** Longitud mínima de la descripción cuando el motivo es "Otro". */
        const val MIN_OTHER_DETAILS = 10

        /** Longitud máxima de la descripción. */
        const val MAX_DETAILS = 500
    }
}
