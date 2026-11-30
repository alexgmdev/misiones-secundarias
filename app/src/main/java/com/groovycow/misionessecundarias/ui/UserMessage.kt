package com.groovycow.misionessecundarias.ui

private val technicalMarkers = listOf("http://", "https://", "Headers", "Bearer", "URL:")

/**
 * Mensaje que se puede mostrar al usuario ante un error.
 *
 * Solo se conserva el texto de las reglas de negocio, que se lanzan como [IllegalStateException].
 * Los errores del servidor o de red pueden incluir la URL, las cabeceras y el token de sesión.
 *
 * @param fallback Texto que se muestra cuando el error no es apto para la interfaz.
 */
fun Throwable.userMessage(fallback: String): String =
    message
        ?.takeIf { this is IllegalStateException && it.isNotBlank() }
        ?.takeIf { text -> technicalMarkers.none { text.contains(it, ignoreCase = true) } }
        ?: fallback
