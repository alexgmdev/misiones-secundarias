package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.AccountAccessRepository
import kotlin.coroutines.cancellation.CancellationException

class SubmitAccountAppealUseCase(private val repository: AccountAccessRepository) {
    suspend operator fun invoke(reason: String): Result<Unit> =
        try {
            val normalizedReason = reason.trim()
            require(normalizedReason.length in 10..2000) { "Explica tu apelación en 10 a 2.000 caracteres." }
            repository.submitAppeal(normalizedReason)
            Result.success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
