package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.PanicAlert
import com.groovycow.misionessecundarias.domain.repository.EmergencyRepository
import kotlin.coroutines.cancellation.CancellationException

/** Obtiene las alertas de pánico abiertas para moderación (HU-073). */
class GetPanicAlertsUseCase(
    private val repository: EmergencyRepository,
) {
    /**
     * @return [Result.success] con las alertas `Abiertas`, la más reciente primero; [Result.failure] si falla.
     * @throws CancellationException Si se cancela la coroutine.
     */
    suspend operator fun invoke(): Result<List<PanicAlert>> =
        try {
            Result.success(repository.getOpenPanicAlerts().sortedByDescending { it.createdAt })
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
