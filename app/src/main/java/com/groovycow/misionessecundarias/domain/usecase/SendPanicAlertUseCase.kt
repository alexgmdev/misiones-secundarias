package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.DeviceLocation
import com.groovycow.misionessecundarias.domain.model.PanicAlertResult
import com.groovycow.misionessecundarias.domain.repository.EmergencyRepository
import com.groovycow.misionessecundarias.domain.repository.LocationProvider
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

/** Envía una alerta de pánico con la ubicación disponible, sin depender de ella (HU-073). */
class SendPanicAlertUseCase(
    private val repository: EmergencyRepository,
    private val locationProvider: LocationProvider,
) {
    /**
     * Espera la ubicación como máximo [LOCATION_TIMEOUT_MILLIS]; sin permiso, sin señal o al agotarse el tiempo
     * envía la alerta sin coordenadas.
     *
     * @param missionId Misión en la que se activa el botón.
     * @return [Result.success] con [PanicAlertResult], o [Result.failure] con el error del servidor.
     * @throws CancellationException Si se cancela la coroutine.
     */
    suspend operator fun invoke(missionId: String): Result<PanicAlertResult> =
        try {
            val location = readLocation()
            repository.sendPanicAlert(missionId, location)
            Result.success(PanicAlertResult(sentWithLocation = location != null))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }

    private suspend fun readLocation(): DeviceLocation? =
        try {
            withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) { locationProvider.currentLocation() }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") exception: Exception,
        ) {
            null
        }

    /** Constantes del caso de uso. */
    companion object {
        /** Tiempo máximo de espera de la ubicación, en milisegundos. */
        const val LOCATION_TIMEOUT_MILLIS = 5_000L
    }
}
