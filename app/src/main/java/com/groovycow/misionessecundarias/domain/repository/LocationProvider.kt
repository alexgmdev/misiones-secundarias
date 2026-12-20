package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.DeviceLocation

/** Obtiene la ubicación actual del dispositivo sin pedir permisos. */
interface LocationProvider {
    /** @return La ubicación actual, o `null` si no hay permiso, señal o falló la lectura. */
    suspend fun currentLocation(): DeviceLocation?
}
