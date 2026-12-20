package com.groovycow.misionessecundarias.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Rango o período de tiempo para filtrar métricas operativas. */
enum class AdminTimePeriod(val label: String) {
    ALL("Todo el historial"),
    TODAY("Hoy"),
    WEEK("Últimos 7 días"),
    MONTH("Últimos 30 días"),
}

/** Conteo de misiones por estado operativo. */
@Serializable
data class MissionStatusCount(
    val status: String,
    val count: Int,
)

/**
 * Métricas operativas globales de la aplicación para el Panel Administrativo.
 *
 * @property totalUsers Usuarios totales registrados en la plataforma (conservado globalmente en HU-092).
 * @property publishedMissions Misiones en estado publicada.
 * @property activeMissions Misiones activas (asignadas o en progreso).
 * @property completedMissions Misiones en estado completada.
 * @property pendingReports Reportes pendientes o en revisión.
 * @property suspendedMissions Misiones en estado suspendida.
 * @property statusDistribution Distribución de misiones por estado (excluyendo 'Borrador').
 * @property priorityReports Vista previa de reportes que requieren atención urgente (prioridad Alta/Media).
 */
@Serializable
data class AdminMetrics(
    @SerialName("total_users") val totalUsers: Int = 0,
    @SerialName("published_missions") val publishedMissions: Int = 0,
    @SerialName("active_missions") val activeMissions: Int = 0,
    @SerialName("completed_missions") val completedMissions: Int = 0,
    @SerialName("pending_reports") val pendingReports: Int = 0,
    @SerialName("suspended_missions") val suspendedMissions: Int = 0,
    val statusDistribution: List<MissionStatusCount> = emptyList(),
    val priorityReports: List<ModerationReport> = emptyList(),
)
