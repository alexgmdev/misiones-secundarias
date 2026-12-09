package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.AdminMetrics
import com.groovycow.misionessecundarias.domain.model.AdminValidationException
import com.groovycow.misionessecundarias.domain.model.PublicationMetrics
import com.groovycow.misionessecundarias.domain.repository.AdminRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Count
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.logging.Level
import java.util.logging.Logger

class AdminRepositoryImpl(
    private val supabase: SupabaseClient,
) : AdminRepository {
    override suspend fun getUserRole(): String =
        withContext(Dispatchers.IO) {
            val userId = currentUserId()
            val profileRole =
                supabase.from("profiles")
                    .select(columns = Columns.raw("role")) {
                        filter { eq("id", userId) }
                    }
                    .decodeSingleOrNull<UserRoleDto>()
                    ?.role

            profileRole ?: "user"
        }

    override suspend fun getOperationalMetrics(): AdminMetrics =
        withContext(Dispatchers.IO) {
            try {
                fetchMetricsInternal()
            } catch (exception: Exception) {
                LOGGER.log(Level.SEVERE, "Error al consultar métricas operativas", exception)
                throw exception
            }
        }

    override suspend fun getPublicationMetrics(): PublicationMetrics =
        withContext(Dispatchers.IO) {
            val published = async { countMissions(listOf(PUBLISHED)) }
            val completed = async { countMissions(listOf(COMPLETED)) }
            val active = async { countMissions(ACTIVE_STATUSES) }
            val reports =
                async {
                    supabase.from("moderation_reports")
                        .select(columns = Columns.raw("id"), head = true) { count(Count.EXACT) }
                        .countOrNull() ?: error("El servidor no devolvió el total de reportes.")
                }

            PublicationMetrics(
                publishedMissions = published.await(),
                completedMissions = completed.await(),
                activeMissions = active.await(),
                receivedReports = reports.await(),
            )
        }

    private suspend fun countMissions(statuses: List<String>): Long =
        supabase.from("missions")
            .select(columns = Columns.raw("id"), head = true) {
                count(Count.EXACT)
                filter { isIn("status", statuses) }
            }
            .countOrNull() ?: error("El servidor no devolvió el total de misiones.")

    private suspend fun fetchMetricsInternal(): AdminMetrics {
        val missions =
            supabase.from("missions")
                .select(columns = Columns.raw("id,status"))
                .decodeList<MissionStatusDto>()

        val totalUsers =
            supabase.from("profiles")
                .select(columns = Columns.raw("id"))
                .decodeList<IdDto>()
                .size

        val acceptedSolvers =
            supabase.from("applications")
                .select(columns = Columns.raw("solver_id")) {
                    filter { eq("status", "Aceptado") }
                }
                .decodeList<SolverIdDto>()
                .map { it.solverId }
                .distinct()
                .size

        val totalMissions = missions.size
        val activeMissions = missions.count { it.status in ACTIVE_STATUSES }
        val completedMissions = missions.count { it.status == COMPLETED }

        return AdminMetrics(
            totalMissions = totalMissions,
            activeMissions = activeMissions,
            completedMissions = completedMissions,
            totalUsers = totalUsers,
            activeSolvers = acceptedSolvers,
        )
    }

    private fun currentUserId(): String =
        supabase.auth.currentUserOrNull()?.id
            ?: throw AdminValidationException(AdminError.SessionRequired)

    private companion object {
        const val PUBLISHED = "Publicada"
        const val COMPLETED = "Completada"
        val ACTIVE_STATUSES = listOf(PUBLISHED, "Asignada", "En progreso")
        val LOGGER: Logger = Logger.getLogger(AdminRepositoryImpl::class.java.name)
    }
}

@Serializable
private data class UserRoleDto(
    val role: String? = "user",
)

@Serializable
private data class MissionStatusDto(
    val id: String,
    val status: String,
)

@Serializable
private data class IdDto(
    val id: String,
)

@Serializable
private data class SolverIdDto(
    @SerialName("solver_id") val solverId: String,
)
