package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationSanction
import com.groovycow.misionessecundarias.domain.model.MyReport
import com.groovycow.misionessecundarias.domain.model.NewReport
import com.groovycow.misionessecundarias.domain.model.ReceivedUserReport
import com.groovycow.misionessecundarias.domain.model.ReportPriority
import com.groovycow.misionessecundarias.domain.model.ReportSortOrder
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.model.ReportedUserProfile

interface ModerationRepository {
    /** Obtiene el rol del usuario autenticado ('user', 'moderator', 'admin'). */
    suspend fun getUserRole(): String

    /** Consulta la lista de reportes de moderación con filtros y criterio de ordenamiento. */
    suspend fun getReports(
        priorityFilter: ReportPriority? = null,
        statusFilter: ReportStatus? = null,
        targetTypeFilter: String? = null,
        sortOrder: ReportSortOrder = ReportSortOrder.PRIORITY_HIGH_FIRST,
    ): List<ModerationReport>

    /** Datos públicos y antecedentes de moderación del usuario denunciado. */
    suspend fun getReportedUserProfile(userId: String): ReportedUserProfile?

    suspend fun getReportsReceivedByUser(userId: String): List<ReceivedUserReport>

    suspend fun getSanctionsForUser(userId: String): List<ModerationSanction>

    /** Cambia un reporte pendiente a revisión y genera la notificación al denunciante. */
    suspend fun markReportInReview(reportId: String): ReportStatus

    /** Oculta o restaura la misión asociada a un reporte, sin cambiar su estado operativo. */
    suspend fun setReportedMissionHidden(
        reportId: String,
        hidden: Boolean,
    ): Boolean

    /** Suspende definitivamente la misión reportada, cancela sus postulaciones activas y registra el motivo. */
    suspend fun suspendReportedMission(
        reportId: String,
        reason: String,
    ): Boolean

    /** Archiva el reporte como desestimado por ser infundado, sin aplicar sanciones. */
    suspend fun dismissReport(reportId: String): ReportStatus

    /** Suspende la cuenta del usuario reportado y registra la sanción. */
    suspend fun suspendReportedUser(
        reportId: String,
        reason: String,
    ): Boolean

    /** Desactiva y anonimiza la cuenta del usuario reportado, resuelve el reporte y registra la sanción (HU-012). */
    suspend fun deactivateReportedUser(
        reportId: String,
        reason: String,
    ): Boolean

    /**
     * Envía un reporte de misión o usuario mediante el RPC `submit_moderation_report`.
     *
     * @throws IllegalStateException con el mensaje de negocio si el servidor rechaza el reporte.
     */
    suspend fun submitReport(report: NewReport)

    /** Reportes enviados por el usuario actual mediante el RPC `get_my_reports` (solo datos públicos de seguimiento). */
    suspend fun getMyReports(): List<MyReport>
}
