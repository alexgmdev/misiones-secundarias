package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.AppealRepository
import kotlin.coroutines.cancellation.CancellationException

/** Aprueba (HU-112) o rechaza (HU-113) una apelación; el rechazo exige una respuesta. */
class ResolveAppealUseCase(private val repository: AppealRepository) {
    suspend operator fun invoke(
        appealId: String,
        approve: Boolean,
        response: String,
    ): Result<Unit> =
        try {
            val text = response.trim()
            check(approve || text.length in MIN_RESPONSE..MAX_RESPONSE) { "La respuesta debe tener entre 10 y 500 caracteres." }
            repository.resolve(appealId, approve, text.ifEmpty { null })
            Result.success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }

    companion object {
        const val MIN_RESPONSE = 10
        const val MAX_RESPONSE = 500
    }
}
