package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.ApplicationRepository
import kotlin.coroutines.cancellation.CancellationException

/** Retira al solucionador aceptado de una misión en curso (HU-074). */
class AbandonMissionUseCase(
    private val repository: ApplicationRepository,
) {
    /**
     * @param applicationId Identificador de la postulación `Aceptado` del usuario actual.
     * @return [Result.success] si quedó `Abandonado`; [Result.failure] con [IllegalStateException] si el servidor
     * rechaza la operación por una regla de negocio.
     * @throws CancellationException Si se cancela la coroutine.
     */
    suspend operator fun invoke(applicationId: String): Result<Unit> =
        try {
            repository.abandonMission(applicationId)
            Result.success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
