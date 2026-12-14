package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.AccountAppeal
import com.groovycow.misionessecundarias.domain.repository.AppealRepository
import kotlin.coroutines.cancellation.CancellationException

/** Lista las apelaciones de cuenta para moderación (HU-107). */
class GetAccountAppealsUseCase(private val repository: AppealRepository) {
    suspend operator fun invoke(): Result<List<AccountAppeal>> =
        try {
            Result.success(repository.getAppeals())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
