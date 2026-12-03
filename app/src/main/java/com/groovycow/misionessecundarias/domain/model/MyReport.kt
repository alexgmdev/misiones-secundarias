package com.groovycow.misionessecundarias.domain.model

/**
 * Estado de un reporte tal como lo ve quien lo envió: oculta los estados internos de moderación (HU-103).
 *
 * @property label Texto mostrado al usuario.
 */
enum class PublicReportStatus(val label: String) {
    RECEIVED("Recibido"),
    IN_REVIEW("En revisión por moderación"),
    RESOLVED("Resuelto"),
    ;

    companion object {
        /**
         * Traduce un estado interno (`Pendiente`, `En revisión`, `Resuelto`, `Desestimado`) o una etiqueta
         * pública al estado público. Los valores desconocidos se muestran como [RECEIVED].
         */
        fun fromDb(value: String?): PublicReportStatus =
            when (value) {
                "En revisión", IN_REVIEW.label -> IN_REVIEW
                "Resuelto", "Desestimado" -> RESOLVED
                else -> RECEIVED
            }
    }
}

/**
 * Reporte enviado por el usuario actual, con solo los datos públicos de su seguimiento.
 *
 * @property id Identificador del reporte.
 * @property targetType Tipo de destino: "Misión" o "Usuario".
 * @property targetLabel Título de la misión o apodo del usuario reportado.
 * @property reason Motivo elegido al reportar.
 * @property publicStatus Estado público del seguimiento.
 * @property createdAt Fecha de envío en formato ISO 8601.
 */
data class MyReport(
    val id: String,
    val targetType: String,
    val targetLabel: String,
    val reason: String,
    val publicStatus: PublicReportStatus,
    val createdAt: String,
)
