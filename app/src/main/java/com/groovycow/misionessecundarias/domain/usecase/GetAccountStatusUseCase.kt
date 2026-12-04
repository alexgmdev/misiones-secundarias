package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.AccountStatus
import com.groovycow.misionessecundarias.domain.repository.AccountAccessRepository
import kotlin.coroutines.cancellation.CancellationException

/** Consulta el estado tipado de la cuenta del usuario autenticado (activa, suspendida o desactivada). */
class GetAccountStatusUseCase(private val repository: AccountAccessRepository) {
    /**
     * @return [Result.success] con el [AccountStatus] (desconocido se trata como activa); [Result.failure] ante errores.
     * @throws CancellationException Si se cancela la coroutine.
     */
    suspend operator fun invoke(): Result<AccountStatus> =
        try {
            Result.success(AccountStatus.fromRemote(repository.getMyAccountStatus()))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
