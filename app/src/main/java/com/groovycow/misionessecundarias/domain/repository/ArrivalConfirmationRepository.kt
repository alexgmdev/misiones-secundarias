package com.groovycow.misionessecundarias.domain.repository

data class PendingArrivalConfirmation(
    val applicationId: String,
    val participantName: String,
)

interface ArrivalConfirmationRepository {
    suspend fun getPendingConfirmations(missionId: String): List<PendingArrivalConfirmation>

    suspend fun confirmArrival(
        missionId: String,
        applicationId: String,
    ): Boolean
}
