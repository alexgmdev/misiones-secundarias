package com.groovycow.misionessecundarias.data.repository

/** Traduce los errores del RPC `submit_moderation_report` a mensajes de negocio legibles. */
internal object SubmitReportErrorMapper {
    private const val DUPLICATE = "Ya tienes un reporte abierto sobre esto"
    private const val GENERIC = "No fue posible enviar el reporte. Intenta de nuevo."

    private val businessMessages =
        listOf(
            DUPLICATE,
            "No puedes reportarte a ti mismo",
            "No puedes reportar tu propia misión",
            "Lo que intentas reportar ya no está disponible",
            "Lo que intentas reportar no es válido",
            "Selecciona un motivo",
            "Describe el motivo (mínimo 10 caracteres)",
            "La descripción no puede superar 500 caracteres",
        )

    /**
     * @param serverText Texto devuelto por el servidor (mensaje, código o ambos); puede ser `null`.
     * @param cause Error original, que se conserva como causa.
     * @return [IllegalStateException] con el mensaje de negocio, o uno genérico sin detalles técnicos.
     */
    fun map(
        serverText: String?,
        cause: Throwable,
    ): Throwable {
        val text = serverText.orEmpty()
        val message =
            businessMessages.firstOrNull { text.contains(it) }
                ?: DUPLICATE.takeIf {
                    text.contains("23505") || text.contains("moderation_reports_open_unique") ||
                        text.contains("duplicate key", ignoreCase = true)
                }
                ?: GENERIC
        return IllegalStateException(message, cause)
    }
}
