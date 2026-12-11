package com.groovycow.misionessecundarias.data.repository

/** Traduce los errores de los RPC de apelaciones a mensajes de negocio, sin detalles técnicos. */
internal object AppealErrorMapper {
    private const val GENERIC = "No fue posible completar la operación. Intenta de nuevo."

    private val businessMessages =
        listOf(
            "Solo un moderador activo puede ver las apelaciones.",
            "Solo un moderador activo puede resolver apelaciones.",
            "La respuesta debe contener entre 10 y 500 caracteres.",
            "No se encontró la apelación.",
            "La apelación ya fue resuelta.",
            "La apelación no corresponde a una suspensión vigente.",
            "La cuenta está desactivada y no se puede reactivar.",
            "La apelación debe contener entre 10 y 2.000 caracteres.",
            "Solo una cuenta suspendida puede presentar esta apelación.",
            "Ya existe una apelación pendiente de revisión.",
            "Tu apelación fue rechazada y la suspensión es definitiva.",
        )

    fun map(
        serverText: String?,
        cause: Throwable,
    ): Throwable {
        val text = serverText.orEmpty()
        return IllegalStateException(businessMessages.firstOrNull { text.contains(it) } ?: GENERIC, cause)
    }
}
