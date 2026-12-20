package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.repository.ArrivalConfirmationRepository
import com.groovycow.misionessecundarias.domain.repository.PendingArrivalConfirmation
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class ArrivalConfirmationRepositoryImpl(
    private val supabase: SupabaseClient,
) : ArrivalConfirmationRepository {
    override suspend fun getPendingConfirmations(missionId: String): List<PendingArrivalConfirmation> =
        withContext(Dispatchers.IO) {
            supabase.postgrest
                .rpc("get_pending_arrival_confirmations", buildJsonObject { put("p_mission_id", missionId) })
                .decodeList<PendingArrivalConfirmationDto>()
                .map { PendingArrivalConfirmation(it.applicationId, it.participantName) }
        }

    override suspend fun confirmArrival(
        missionId: String,
        applicationId: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val parameters =
                buildJsonObject {
                    put("p_mission_id", missionId)
                    put("p_application_id", applicationId)
                }

            supabase.postgrest.rpc("confirm_arrival", parameters).decodeAs<Boolean>()
        }
}

@Serializable
private data class PendingArrivalConfirmationDto(
    @SerialName("application_id") val applicationId: String,
    @SerialName("participant_name") val participantName: String,
)
