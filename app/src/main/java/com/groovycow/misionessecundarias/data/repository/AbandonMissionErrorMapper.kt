package com.groovycow.misionessecundarias.data.repository

/** Traduce los errores del RPC `abandon_mission` a mensajes de negocio legibles. */
internal object AbandonMissionErrorMapper {
    private const val GENERIC = "No fue posible abandonar la misión. Intenta de nuevo."

    private val businessMessages =
        listOf(
            "Solo puedes abandonar una misión en progreso",
            "Esta postulación no te pertenece",
            "Tu cuenta no está activa",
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
        return IllegalStateException(businessMessages.firstOrNull { text.contains(it) } ?: GENERIC, cause)
    }
}
