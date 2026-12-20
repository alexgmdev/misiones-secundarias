package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.MissionSessionRequiredException
import com.groovycow.misionessecundarias.domain.model.MissionStrikeAppeal
import com.groovycow.misionessecundarias.domain.model.MissionStrikeCandidate
import com.groovycow.misionessecundarias.domain.model.OwnMissionStrike
import com.groovycow.misionessecundarias.domain.repository.MissionStrikeRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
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

    override suspend fun getOwnStrikes(): List<OwnMissionStrike> =
        withContext(Dispatchers.IO) {
            val solverId = supabase.auth.currentUserOrNull()?.id ?: throw MissionSessionRequiredException()
            val strikes =
                supabase.from("mission_lateness_strikes")
                    .select(Columns.raw("id,reason,assigned_at,missions(title)")) {
                        filter { eq("solver_id", solverId) }
                        order("assigned_at", Order.DESCENDING)
                    }.decodeList<OwnStrikeDto>()
            if (strikes.isEmpty()) return@withContext emptyList()

            val appeals =
                supabase.from("mission_strike_appeals")
                    .select(Columns.raw("strike_id,justification,submitted_at")) {
                        filter { isIn("strike_id", strikes.map { it.id }) }
                    }.decodeList<StrikeAppealDto>()
                    .associateBy { it.strikeId }

            strikes.map { strike ->
                val appeal = appeals[strike.id]?.let { MissionStrikeAppeal(it.justification, it.submittedAt) }
                OwnMissionStrike(strike.id, strike.mission?.title, strike.reason, strike.assignedAt, appeal)
            }
        }

    override suspend fun submitAppeal(
        strikeId: String,
        justification: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val parameters =
                buildJsonObject {
                    put("p_strike_id", strikeId)
                    put("p_justification", justification)
                }

            supabase.postgrest.rpc("submit_mission_strike_appeal", parameters).decodeAs<Boolean>()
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

@Serializable
private data class OwnStrikeDto(
    val id: String,
    val reason: String,
    @SerialName("assigned_at") val assignedAt: String,
    @SerialName("missions") val mission: StrikeMissionTitleDto? = null,
)

@Serializable
private data class StrikeMissionTitleDto(val title: String)

@Serializable
private data class StrikeAppealDto(
    @SerialName("strike_id") val strikeId: String,
    val justification: String,
    @SerialName("submitted_at") val submittedAt: String,
)
