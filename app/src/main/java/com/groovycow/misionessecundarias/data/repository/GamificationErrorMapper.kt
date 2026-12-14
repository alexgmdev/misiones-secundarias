package com.groovycow.misionessecundarias.data.repository

import java.io.IOException

/**
 * Traduce errores de PostgREST y de red del progreso de gamificación a [IllegalStateException]
 * con mensajes legibles en español. Es puro y no depende del SDK de Supabase.
 */
class GamificationErrorMapper {
    /**
     * Traduce una respuesta de error HTTP de un RPC.
     *
     * @param body Cuerpo o descripción del error (puede incluir el código SQL), o null.
     * @param statusCode Código de estado HTTP.
     * @return La excepción con el mensaje para el usuario.
     */
    fun mapRest(
        body: String?,
        statusCode: Int,
    ): IllegalStateException =
        IllegalStateException(
            when {
                body?.contains(RAISE_EXCEPTION) == true -> USER_MESSAGES.firstOrNull { body.contains(it) } ?: GENERIC_MESSAGE
                body?.contains(FORBIDDEN_CODE) == true || statusCode == UNAUTHORIZED || statusCode == FORBIDDEN -> SESSION_MESSAGE
                else -> GENERIC_MESSAGE
            },
        )

    /**
     * Traduce una excepción de transporte (sin respuesta HTTP).
     *
     * @param throwable Excepción capturada.
     * @return Mensaje de conexión si la causa es de red o tiempo de espera; genérico en otro caso.
     */
    fun mapTransport(throwable: Throwable): IllegalStateException =
        IllegalStateException(
            if (generateSequence(throwable) { it.cause }.any { it is IOException }) NO_CONNECTION_MESSAGE else GENERIC_MESSAGE,
        )

    /**
     * Indica si el error revela que el SQL de HU-081 aún no está aplicado (función o columna inexistente).
     *
     * @param body Cuerpo o descripción del error, o null.
     * @param statusCode Código de estado HTTP.
     */
    fun isMissingBackend(
        body: String?,
        statusCode: Int,
    ): Boolean = statusCode == NOT_FOUND || MISSING_CODES.any { body?.contains(it) == true }

    companion object {
        /** Mensaje genérico para fallos no clasificados. */
        const val GENERIC_MESSAGE = "No se pudo cargar tu progreso"

        /** Mensaje cuando no hay sesión o permiso. */
        const val SESSION_MESSAGE = "Tu sesión no es válida. Inicia sesión de nuevo."

        /** Mensaje cuando no hay conexión. */
        const val NO_CONNECTION_MESSAGE = "Sin conexión. Revisa tu internet e inténtalo de nuevo."

        private const val RAISE_EXCEPTION = "P0001"
        private const val FORBIDDEN_CODE = "42501"
        private const val UNAUTHORIZED = 401
        private const val FORBIDDEN = 403
        private const val NOT_FOUND = 404
        private val USER_MESSAGES = listOf("Este marco aún está bloqueado", "Marco no disponible")

        // PGRST202/PGRST204: función o columna fuera del schema cache; 42883: función; 42703: columna; 42P01: tabla.
        private val MISSING_CODES = listOf("PGRST202", "PGRST204", "42883", "42703", "42P01")
    }
}
