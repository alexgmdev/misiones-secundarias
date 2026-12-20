package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.SurrenderRequest
import com.groovycow.misionessecundarias.domain.model.SurrenderStatus
import com.groovycow.misionessecundarias.domain.repository.SurrenderRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Rendición sobre Supabase; RLS limita la solicitud al publicador y el voto al solucionador aceptado. */
class SurrenderRepositoryImpl(
    private val supabase: SupabaseClient,
) : SurrenderRepository {
    override suspend fun getLatest(missionId: String): SurrenderRequest? =
        withContext(Dispatchers.IO) {
            val row =
                supabase.from(TABLE)
                    .select {
                        filter { eq("mission_id", missionId) }
                        order("created_at", Order.DESCENDING)
                        limit(1)
                    }
                    .decodeList<RequestRow>()
                    .firstOrNull() ?: return@withContext null
            val status = SurrenderStatus.fromDatabaseValue(row.status) ?: return@withContext null
            // RLS entrega todos los votos al publicador y solo el propio a cada solucionador.
            val votes =
                supabase.from(VOTES_TABLE)
                    .select { filter { eq("request_id", row.id) } }
                    .decodeList<VoteRow>()
            SurrenderRequest(
                id = row.id,
                status = status,
                approvals = votes.count { it.approves },
                rejections = votes.count { !it.approves },
                myVote = votes.firstOrNull { it.solverId == currentUserId() }?.approves,
            )
        }

    override suspend fun request(missionId: String) =
        withContext(Dispatchers.IO) {
            supabase.from(TABLE).insert(NewRequestRow(missionId))
            Unit
        }

    override suspend fun vote(
        requestId: String,
        approves: Boolean,
    ) = withContext(Dispatchers.IO) {
        supabase.from(VOTES_TABLE).insert(VoteRow(requestId, currentUserId(), approves))
        Unit
    }

    private fun currentUserId(): String = supabase.auth.currentUserOrNull()?.id ?: error("Debes iniciar sesión para continuar.")

    @Serializable
    private data class RequestRow(
        val id: String,
        val status: String,
    )

    @Serializable
    private data class VoteRow(
        @SerialName("request_id") val requestId: String,
        @SerialName("solver_id") val solverId: String,
        val approves: Boolean,
    )

    /** El estado y la fecha los fija la base de datos. */
    @Serializable
    private data class NewRequestRow(
        @SerialName("mission_id") val missionId: String,
    )

    private companion object {
        const val TABLE = "mission_surrender_requests"
        const val VOTES_TABLE = "mission_surrender_votes"
    }
}
