package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.MissionStrikeCandidate
import com.groovycow.misionessecundarias.domain.repository.MissionStrikeRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

class MissionStrikeRepositoryImpl(private val supabase: SupabaseClient) : MissionStrikeRepository {
    override suspend fun getCandidates(missionId: String): List<MissionStrikeCandidate> =
        withContext(Dispatchers.IO) {
            supabase.postgrest
                .rpc("get_mission_strike_candidates", buildJsonObject { put("p_mission_id", missionId) })
                .decodeList<MissionStrikeCandidate>()
        }

    override suspend fun assignStrike(
        missionId: String,
        applicationId: String,
        reason: String,
    ): String? =
        withContext(Dispatchers.IO) {
            val parameters =
                buildJsonObject {
                    put("p_mission_id", missionId)
                    put("p_application_id", applicationId)
                    put("p_reason", reason)
                }

            supabase.postgrest.rpc("assign_mission_lateness_strike", parameters).decodeAs<JsonPrimitive>().contentOrNull
        }
}
