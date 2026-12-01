package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.AccountAccessRepository
import kotlin.coroutines.cancellation.CancellationException

class GetMyAccountStatusUseCase(private val repository: AccountAccessRepository) {
    suspend operator fun invoke(): Result<Boolean> =
        try {
            Result.success(repository.getMyAccountStatus().equals(SUSPENDED_STATUS, ignoreCase = true))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }

    private companion object {
        const val SUSPENDED_STATUS = "Suspendida"
    }
}
