package com.groovycow.misionessecundarias.data.repository

/** Traduce los errores de los RPC de desactivación de cuenta a mensajes de negocio legibles (HU-012). */
internal object AccountDeactivationErrorMapper {
    private const val GENERIC = "No fue posible desactivar la cuenta. Intenta de nuevo."

    private val businessMessages =
        listOf(
            "No puedes desactivar tu cuenta mientras tengas misiones en progreso",
            "Solo moderación puede desactivar cuentas",
            "La cuenta ya está desactivada.",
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
