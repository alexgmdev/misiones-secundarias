package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationSanction
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.MyReport
import com.groovycow.misionessecundarias.domain.model.NewReport
import com.groovycow.misionessecundarias.domain.model.PublicReportStatus
import com.groovycow.misionessecundarias.domain.model.ReceivedUserReport
import com.groovycow.misionessecundarias.domain.model.ReportPriority
import com.groovycow.misionessecundarias.domain.model.ReportSortOrder
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.model.ReportedUserProfile
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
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
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.logging.Level
import java.util.logging.Logger

class ModerationRepositoryImpl(
    private val supabase: SupabaseClient,
) : ModerationRepository {
    override suspend fun getUserRole(): String =
        withContext(Dispatchers.IO) {
            val userId = currentUserId()
            val profileRole =
                supabase.from("profiles")
                    .select(columns = Columns.raw("role")) {
                        filter { eq("id", userId) }
                    }
                    .decodeSingleOrNull<ModerationUserRoleDto>()
                    ?.role

            profileRole ?: "user"
        }

    override suspend fun getReports(
        priorityFilter: ReportPriority?,
        statusFilter: ReportStatus?,
        targetTypeFilter: String?,
        sortOrder: ReportSortOrder,
    ): List<ModerationReport> =
        withContext(Dispatchers.IO) {
            try {
                fetchReportsInternal(priorityFilter, statusFilter, targetTypeFilter, sortOrder)
            } catch (exception: Exception) {
                LOGGER.log(Level.SEVERE, "Error al consultar los reportes de moderación", exception)
                throw exception
            }
        }

    override suspend fun getReportedUserProfile(userId: String): ReportedUserProfile? =
        withContext(Dispatchers.IO) {
            supabase.from("profiles")
                .select(columns = Columns.raw("id,full_name,nickname,description,created_at")) {
                    filter { eq("id", userId) }
                }
                .decodeSingleOrNull<ReportedUserProfile>()
        }

    override suspend fun getReportsReceivedByUser(userId: String): List<ReceivedUserReport> =
        withContext(Dispatchers.IO) {
            supabase.from("moderation_reports")
                .select(columns = Columns.raw("id,reason,details,status,priority,created_at")) {
                    filter {
                        eq("target_type", "Usuario")
                        eq("target_id", userId)
                    }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<ReceivedUserReport>()
        }

    override suspend fun getSanctionsForUser(userId: String): List<ModerationSanction> =
        withContext(Dispatchers.IO) {
            supabase.from("moderation_sanctions")
                .select(columns = Columns.raw("id,sanction_type,reason,status,created_at,ends_at")) {
                    filter { eq("user_id", userId) }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<ModerationSanction>()
        }

    override suspend fun markReportInReview(reportId: String): ReportStatus =
        withContext(Dispatchers.IO) {
            val result =
                supabase.postgrest
                    .rpc("mark_moderation_report_in_review", buildJsonObject { put("p_report_id", reportId) })
                    .decodeAs<String>()
            ReportStatus.fromDbValue(result)
        }

    override suspend fun setReportedMissionHidden(
        reportId: String,
        hidden: Boolean,
    ): Boolean =
        withContext(Dispatchers.IO) {
            supabase.postgrest
                .rpc(
                    "set_reported_mission_hidden",
                    buildJsonObject {
                        put("p_report_id", reportId)
                        put("p_hidden", hidden)
                    },
                )
                .decodeAs<Boolean>()
        }

    override suspend fun suspendReportedMission(
        reportId: String,
        reason: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            supabase.postgrest
                .rpc(
                    "suspend_reported_mission",
                    buildJsonObject {
                        put("p_report_id", reportId)
                        put("p_reason", reason.trim())
                    },
                )
                .decodeAs<Boolean>()
        }

    override suspend fun dismissReport(reportId: String): ReportStatus =
        withContext(Dispatchers.IO) {
            val result =
                supabase.postgrest
                    .rpc("dismiss_moderation_report", buildJsonObject { put("p_report_id", reportId) })
                    .decodeAs<String>()
            ReportStatus.fromDbValue(result)
        }

    override suspend fun suspendReportedUser(
        reportId: String,
        reason: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            supabase.postgrest
                .rpc(
                    "suspend_reported_user",
                    buildJsonObject {
                        put("p_report_id", reportId)
                        put("p_reason", reason.trim())
                    },
                )
                .decodeAs<Boolean>()
        }

    override suspend fun deactivateReportedUser(
        reportId: String,
        reason: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            try {
                supabase.postgrest
                    .rpc(
                        "moderator_deactivate_account",
                        buildJsonObject {
                            put("p_report_id", reportId)
                            put("p_reason", reason.trim())
                        },
                    ).decodeAs<Boolean>()
            } catch (exception: RestException) {
                throw AccountDeactivationErrorMapper.map("${exception.error} ${exception.description.orEmpty()}", exception)
            }
        }

    override suspend fun submitReport(report: NewReport) {
        withContext(Dispatchers.IO) {
            try {
                supabase.postgrest.rpc(
                    "submit_moderation_report",
                    buildJsonObject {
                        put("p_target_type", report.target.dbType)
                        put("p_target_id", report.target.id)
                        put("p_reason", report.reason.label)
                        put("p_details", report.details.trim())
                    },
                )
            } catch (exception: RestException) {
                throw SubmitReportErrorMapper.map("${exception.error} ${exception.description.orEmpty()}", exception)
            }
        }
    }

    override suspend fun getMyReports(): List<MyReport> =
        withContext(Dispatchers.IO) {
            supabase.postgrest.rpc("get_my_reports")
                .decodeList<MyReportDto>()
                .map {
                    MyReport(it.id, it.targetType, it.targetLabel, it.reason, PublicReportStatus.fromDb(it.publicStatus), it.createdAt)
                }
        }

    private suspend fun fetchReportsInternal(
        priorityFilter: ReportPriority?,
        statusFilter: ReportStatus?,
        targetTypeFilter: String?,
        sortOrder: ReportSortOrder,
    ): List<ModerationReport> {
        return supabase.from("moderation_reports")
            .select(columns = Columns.raw("*, reporter_profile:profiles!moderation_reports_reporter_id_fkey(full_name)")) {
                filter {
                    priorityFilter?.let { eq("priority", it.dbValue) }
                    statusFilter?.let { eq("status", it.dbValue) }
                    targetTypeFilter?.let { eq("target_type", it) }
                }
                when (sortOrder) {
                    ReportSortOrder.DATE_NEWEST_FIRST -> order("created_at", Order.DESCENDING)
                    ReportSortOrder.DATE_OLDEST_FIRST -> order("created_at", Order.ASCENDING)
                    else -> order("created_at", Order.DESCENDING)
                }
            }
            .decodeList<ModerationReport>()
    }

    private fun currentUserId(): String =
        supabase.auth.currentUserOrNull()?.id
            ?: throw ModerationValidationException(ModerationError.SessionRequired)

    private companion object {
        val LOGGER: Logger = Logger.getLogger(ModerationRepositoryImpl::class.java.name)
    }
}

@Serializable
private data class ModerationUserRoleDto(val role: String? = "user")

/** Las 6 columnas que devuelve `get_my_reports()`; nunca incluye prioridad ni sanciones. */
@Serializable
private data class MyReportDto(
    val id: String,
    @SerialName("target_type") val targetType: String,
    @SerialName("target_label") val targetLabel: String,
    val reason: String,
    @SerialName("public_status") val publicStatus: String,
    @SerialName("created_at") val createdAt: String,
)
