package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.MyAppeal
import com.groovycow.misionessecundarias.domain.repository.AccountAccessRepository
import kotlin.coroutines.cancellation.CancellationException

/** Consulta la apelación de la suspensión vigente (HU-102). */
class GetMyAppealUseCase(private val repository: AccountAccessRepository) {
    suspend operator fun invoke(): Result<MyAppeal?> =
        try {
            Result.success(repository.getMyAppeal())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
