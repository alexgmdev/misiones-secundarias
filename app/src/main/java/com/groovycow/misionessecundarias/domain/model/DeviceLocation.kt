package com.groovycow.misionessecundarias.domain.model

/**
 * Ubicación del dispositivo en un instante.
 *
 * @property latitude Latitud en grados (WGS84).
 * @property longitude Longitud en grados (WGS84).
 * @property accuracyMeters Precisión horizontal estimada en metros, o `null` si no se conoce.
 */
data class DeviceLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
)
