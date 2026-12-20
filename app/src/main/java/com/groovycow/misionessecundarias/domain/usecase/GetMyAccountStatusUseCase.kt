package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.AccountStatus
import com.groovycow.misionessecundarias.domain.repository.AccountAccessRepository

/** Indica si la cuenta está suspendida; conserva su contrato `Boolean` y delega en [GetAccountStatusUseCase]. */
class GetMyAccountStatusUseCase(repository: AccountAccessRepository) {
    private val getAccountStatus = GetAccountStatusUseCase(repository)

    /** @return `true` solo cuando la cuenta está suspendida (desactivada y activa devuelven `false`). */
    suspend operator fun invoke(): Result<Boolean> = getAccountStatus().map { it == AccountStatus.SUSPENDED }
}
