package com.groovycow.misionessecundarias.domain.model

import java.util.Locale

/**
 * Alerta de emergencia (botón de pánico) abierta, tal como la ve moderación (HU-073).
 *
 * @property id Identificador de la alerta.
 * @property missionId Misión en la que se activó.
 * @property missionTitle Título de la misión.
 * @property userId Usuario que activó el botón.
 * @property userName Apodo (o nombre) del usuario.
 * @property latitude Latitud, o `null` si no había ubicación.
 * @property longitude Longitud, o `null` si no había ubicación.
 * @property accuracyMeters Precisión en metros, o `null`.
 * @property createdAt Fecha y hora de creación en formato ISO 8601.
 */
data class PanicAlert(
    val id: String,
    val missionId: String,
    val missionTitle: String,
    val userId: String,
    val userName: String,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?,
    val createdAt: String,
) {
    /** `true` si la alerta incluye coordenadas. */
    val hasLocation: Boolean get() = latitude != null && longitude != null

    /** Coordenadas con cinco decimales, o "Ubicación no disponible" si no hay ubicación. */
    val coordinatesLabel: String
        get() =
            if (latitude != null && longitude != null) {
                String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
            } else {
                "Ubicación no disponible"
            }
}

/**
 * Resultado de enviar una alerta de pánico.
 *
 * @property sentWithLocation `true` si la alerta incluyó coordenadas.
 */
data class PanicAlertResult(val sentWithLocation: Boolean)
