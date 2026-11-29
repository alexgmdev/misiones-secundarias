package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.ArrivalConfirmationRepository

class ConfirmArrivalUseCase(
    private val repository: ArrivalConfirmationRepository,
) {
    suspend operator fun invoke(
        missionId: String,
        applicationId: String,
    ): Boolean = repository.confirmArrival(missionId, applicationId)
}
