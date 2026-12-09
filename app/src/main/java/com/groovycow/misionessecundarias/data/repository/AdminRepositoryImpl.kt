package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.AdminMetrics
import com.groovycow.misionessecundarias.domain.model.AdminValidationException
import com.groovycow.misionessecundarias.domain.model.MissionActivityDay
import com.groovycow.misionessecundarias.domain.model.MissionCategoryCount
import com.groovycow.misionessecundarias.domain.model.MissionCategoryDistribution
import com.groovycow.misionessecundarias.domain.model.OperationalPeriodCounts
import com.groovycow.misionessecundarias.domain.model.PublicationMetrics
import com.groovycow.misionessecundarias.domain.repository.AdminRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Count
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.time.YearMonth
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

    override suspend fun getMissionActivity(month: YearMonth): List<MissionActivityDay> =
        queryModeratorMetrics {
            val parameters = buildJsonObject { put("p_month_start", month.atDay(1).toString()) }
            supabase.postgrest.rpc("get_mission_activity_by_day", parameters)
                .decodeList<MissionActivityDayDto>()
                .map { MissionActivityDay(LocalDate.parse(it.date), it.created, it.completed) }
        }

    override suspend fun getMissionCategoryDistribution(): MissionCategoryDistribution =
        queryModeratorMetrics {
            val distribution =
                supabase.postgrest.rpc("get_mission_category_distribution").decodeAs<MissionCategoryDistributionDto>()
            MissionCategoryDistribution(
                total = distribution.total,
                categories = distribution.categories.map { MissionCategoryCount(it.category, it.count) },
            )
        }

    override suspend fun getOperationalMetricsComparison(
        periodA: YearMonth,
        periodB: YearMonth,
    ): OperationalPeriodCounts =
        queryModeratorMetrics {
            val parameters =
                buildJsonObject {
                    put("p_period_a", periodA.atDay(1).toString())
                    put("p_period_b", periodB.atDay(1).toString())
                }
            val counts =
                supabase.postgrest.rpc("get_operational_metrics_comparison", parameters)
                    .decodeAs<OperationalPeriodCountsDto>()
            OperationalPeriodCounts(counts.missionsA, counts.missionsB, counts.usersA, counts.usersB)
        }

    private suspend fun <T> queryModeratorMetrics(query: suspend () -> T): T =
        withContext(Dispatchers.IO) {
            currentUserId()
            try {
                query()
            } catch (exception: RestException) {
                val error =
                    when (exception.statusCode) {
                        401 -> AdminError.SessionRequired
                        403 -> AdminError.AccessDenied
                        else -> throw exception
                    }
                throw AdminValidationException(error)
            }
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

@Serializable
private data class MissionActivityDayDto(
    @SerialName("activity_date") val date: String,
    @SerialName("created_count") val created: Long,
    @SerialName("completed_count") val completed: Long,
)

@Serializable
private data class MissionCategoryDistributionDto(
    @SerialName("total_missions") val total: Long,
    val categories: List<MissionCategoryCountDto>,
)

@Serializable
private data class MissionCategoryCountDto(
    val category: String?,
    @SerialName("mission_count") val count: Long,
)

@Serializable
private data class OperationalPeriodCountsDto(
    @SerialName("missions_a") val missionsA: Long,
    @SerialName("missions_b") val missionsB: Long,
    @SerialName("users_a") val usersA: Long,
    @SerialName("users_b") val usersB: Long,
)
