package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.ProgressSignal
import com.groovycow.misionessecundarias.domain.model.ProgressSignalKind
import com.groovycow.misionessecundarias.domain.repository.ProgressSignalRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Señales sobre Supabase; RLS limita el envío al solucionador aceptado y la lectura al publicador. */
class ProgressSignalRepositoryImpl(
    private val supabase: SupabaseClient,
) : ProgressSignalRepository {
    override suspend fun getSignals(missionId: String): List<ProgressSignal> =
        withContext(Dispatchers.IO) {
            supabase.from(TABLE)
                .select {
                    filter { eq("mission_id", missionId) }
                    order("created_at", Order.DESCENDING)
                    limit(RECENT_LIMIT)
                }
                .decodeList<SignalRow>()
                .mapNotNull { row ->
                    ProgressSignalKind.fromDatabaseValue(row.kind)?.let {
                        ProgressSignal(row.id, row.solverId, it, row.createdAt)
                    }
                }
        }

    override suspend fun send(
        missionId: String,
        kind: ProgressSignalKind,
    ) = withContext(Dispatchers.IO) {
        val solverId = supabase.auth.currentUserOrNull()?.id ?: error("Debes iniciar sesión para continuar.")
        supabase.from(TABLE).insert(NewSignalRow(missionId, solverId, kind.databaseValue))
        Unit
    }

    @Serializable
    private data class SignalRow(
        val id: String,
        @SerialName("solver_id") val solverId: String,
        val kind: String,
        @SerialName("created_at") val createdAt: String? = null,
    )

    @Serializable
    private data class NewSignalRow(
        @SerialName("mission_id") val missionId: String,
        @SerialName("solver_id") val solverId: String,
        val kind: String,
    )

    private companion object {
        const val TABLE = "mission_progress_signals"
        const val RECENT_LIMIT = 20L
    }
}
