package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.SolverMood
import com.groovycow.misionessecundarias.domain.repository.MoodRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ánimos sobre Supabase; RLS limita la escritura al solucionador aceptado y la lectura al publicador. */
class MoodRepositoryImpl(
    private val supabase: SupabaseClient,
) : MoodRepository {
    override suspend fun getMoods(missionId: String): List<SolverMood> =
        withContext(Dispatchers.IO) {
            supabase.from(TABLE)
                .select { filter { eq("mission_id", missionId) } }
                .decodeList<MoodRow>()
                .map { SolverMood(it.solverId, it.isSatisfied, it.updatedAt) }
        }

    override suspend fun getMyMood(missionId: String): Boolean? =
        withContext(Dispatchers.IO) {
            val solverId = currentUserId()
            supabase.from(TABLE)
                .select {
                    filter {
                        eq("mission_id", missionId)
                        eq("solver_id", solverId)
                    }
                }
                .decodeList<MoodRow>()
                .firstOrNull()
                ?.isSatisfied
        }

    override suspend fun setMyMood(
        missionId: String,
        isSatisfied: Boolean,
    ) = withContext(Dispatchers.IO) {
        val solverId = currentUserId()
        // Se actualiza solo `is_satisfied` (único permiso de UPDATE); si la fila no existe, se inserta.
        val updated =
            supabase.from(TABLE)
                .update({ set("is_satisfied", isSatisfied) }) {
                    filter {
                        eq("mission_id", missionId)
                        eq("solver_id", solverId)
                    }
                    select()
                }
                .decodeList<MoodRow>()
        if (updated.isEmpty()) {
            supabase.from(TABLE).insert(NewMoodRow(missionId, solverId, isSatisfied))
        }
        Unit
    }

    private fun currentUserId(): String = supabase.auth.currentUserOrNull()?.id ?: error("Debes iniciar sesión para continuar.")

    @Serializable
    private data class MoodRow(
        @SerialName("solver_id") val solverId: String,
        @SerialName("is_satisfied") val isSatisfied: Boolean,
        @SerialName("updated_at") val updatedAt: String? = null,
    )

    /** La hora (`updated_at`) la fija la base de datos. */
    @Serializable
    private data class NewMoodRow(
        @SerialName("mission_id") val missionId: String,
        @SerialName("solver_id") val solverId: String,
        @SerialName("is_satisfied") val isSatisfied: Boolean,
    )

    private companion object {
        const val TABLE = "mission_moods"
    }
}
