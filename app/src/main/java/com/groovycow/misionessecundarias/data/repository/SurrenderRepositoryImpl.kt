package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.SurrenderRequest
import com.groovycow.misionessecundarias.domain.model.SurrenderStatus
import com.groovycow.misionessecundarias.domain.repository.SurrenderRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Solicitudes sobre Supabase; RLS limita su creación a quien publicó la misión en curso. */
class SurrenderRepositoryImpl(
    private val supabase: SupabaseClient,
) : SurrenderRepository {
    override suspend fun getLatest(missionId: String): SurrenderRequest? =
        withContext(Dispatchers.IO) {
            supabase.from(TABLE)
                .select {
                    filter { eq("mission_id", missionId) }
                    order("created_at", Order.DESCENDING)
                    limit(1)
                }
                .decodeList<RequestRow>()
                .firstOrNull()
                ?.let { row -> SurrenderStatus.fromDatabaseValue(row.status)?.let { SurrenderRequest(row.id, it) } }
        }

    override suspend fun request(missionId: String) =
        withContext(Dispatchers.IO) {
            supabase.from(TABLE).insert(NewRequestRow(missionId))
            Unit
        }

    @Serializable
    private data class RequestRow(
        val id: String,
        val status: String,
    )

    /** El estado y la fecha los fija la base de datos. */
    @Serializable
    private data class NewRequestRow(
        @SerialName("mission_id") val missionId: String,
    )

    private companion object {
        const val TABLE = "mission_surrender_requests"
    }
}
