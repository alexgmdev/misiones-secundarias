package com.groovycow.misionessecundarias.data.repository

/** Traduce los errores de los RPC de pánico a mensajes de negocio legibles. */
internal object PanicErrorMapper {
    private val businessMessages =
        listOf(
            "Solo los participantes de la misión pueden enviar alertas",
            "La misión no está en progreso",
            "Tu cuenta no está activa",
            "Solo moderación puede ver las alertas",
        )

    /**
     * @param serverText Texto devuelto por el servidor (mensaje, código o ambos); puede ser `null`.
     * @param cause Error original.
     * @return [IllegalStateException] con el mensaje de negocio si se reconoce; si no, [cause] sin cambios
     * (la interfaz lo trata como error reintentable).
     */
    fun map(
        serverText: String?,
        cause: Throwable,
    ): Throwable {
        val text = serverText.orEmpty()
        val business = businessMessages.firstOrNull { text.contains(it) } ?: return cause
        return IllegalStateException(business, cause)
    }
}
