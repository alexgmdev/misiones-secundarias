package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.ArrivalConfirmationRepository

class GetPendingArrivalConfirmationsUseCase(
    private val repository: ArrivalConfirmationRepository,
) {
    suspend operator fun invoke(missionId: String) = repository.getPendingConfirmations(missionId)
}
