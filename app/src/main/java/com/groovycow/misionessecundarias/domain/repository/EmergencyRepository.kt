package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.DeviceLocation
import com.groovycow.misionessecundarias.domain.model.PanicAlert

/** Alertas de emergencia durante una misión (HU-073). Las implementaciones lanzan excepciones. */
interface EmergencyRepository {
    /**
     * Registra una alerta de pánico y notifica a moderación.
     *
     * @param missionId Misión `En progreso` en la que participa el usuario.
     * @param location Ubicación disponible, o `null` para enviarla sin coordenadas.
     * @return Identificador de la alerta registrada.
     */
    suspend fun sendPanicAlert(
        missionId: String,
        location: DeviceLocation?,
    ): String

    /** @return Alertas `Abiertas` (solo moderadores). */
    suspend fun getOpenPanicAlerts(): List<PanicAlert>
}
