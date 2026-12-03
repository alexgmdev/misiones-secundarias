package com.groovycow.misionessecundarias.ui.applications

/**
 * Etiqueta que ve el solucionador para el estado de su postulación.
 *
 * Tolerante a estados desconocidos: cualquier valor no reconocido se muestra como "Esperando respuesta".
 */
internal fun applicationStatusLabel(status: String): String =
    when (status) {
        "Aceptado" -> "¡Aceptado!"
        "Rechazado" -> "No seleccionado"
        "Cancelada por moderación" -> "Misión suspendida"
        "Abandonado" -> "Abandonaste esta misión"
        else -> "Esperando respuesta"
    }
