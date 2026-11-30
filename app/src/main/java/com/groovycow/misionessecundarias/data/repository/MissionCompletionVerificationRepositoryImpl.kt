package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.PostMissionSummary
import com.groovycow.misionessecundarias.domain.repository.MissionCompletionVerificationRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class MissionCompletionVerificationRepositoryImpl(
    private val supabase: SupabaseClient,
) : MissionCompletionVerificationRepository {
    override suspend fun getPostMissionSummary(missionId: String): PostMissionSummary? =
        withContext(Dispatchers.IO) {
            supabase.postgrest
                .rpc("get_post_mission_summary", buildJsonObject { put("p_mission_id", missionId) })
                .decodeSingleOrNull<PostMissionSummary>()
        }

    override suspend fun hasVerifiedParticipation(missionId: String): Boolean =
        withContext(Dispatchers.IO) {
            supabase.postgrest
                .rpc("has_mission_participation_verification", buildJsonObject { put("p_mission_id", missionId) })
                .decodeAs<Boolean>()
        }

    override suspend fun verifyParticipation(
        missionId: String,
        code: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val parameters =
                buildJsonObject {
                    put("p_mission_id", missionId)
                    put("p_code", code)
                }

            supabase.postgrest.rpc("verify_mission_participation", parameters).decodeAs<Boolean>()
        }
}
