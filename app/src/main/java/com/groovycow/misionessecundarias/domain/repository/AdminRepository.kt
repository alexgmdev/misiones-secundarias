package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.AdminMetrics
import com.groovycow.misionessecundarias.domain.model.AdminTimePeriod
import com.groovycow.misionessecundarias.domain.model.MissionActivityDay
import com.groovycow.misionessecundarias.domain.model.MissionCategoryDistribution
import com.groovycow.misionessecundarias.domain.model.OperationalPeriodCounts
import com.groovycow.misionessecundarias.domain.model.PublicationMetrics
import java.time.YearMonth

interface AdminRepository {
    /** Obtiene el rol del usuario autenticado (ej. 'user', 'moderator', 'admin'). */
    suspend fun getUserRole(): String

    /** Consulta las métricas operativas de la aplicación con filtros de período y categoría. */
    suspend fun getOperationalMetrics(
        period: AdminTimePeriod = AdminTimePeriod.ALL,
        category: String? = null,
    ): AdminMetrics

    /** Consulta los cuatro totales de la vista Métricas agregadas. */
    suspend fun getPublicationMetrics(): PublicationMetrics

    /** Consulta las misiones creadas y completadas por día en el mes indicado. */
    suspend fun getMissionActivity(month: YearMonth): List<MissionActivityDay>

    /** Consulta el conteo global de misiones por categoría, incluidos los borradores. */
    suspend fun getMissionCategoryDistribution(): MissionCategoryDistribution

    /** Consulta en una sola llamada los cuatro conteos de los meses seleccionados. */
    suspend fun getOperationalMetricsComparison(
        periodA: YearMonth,
        periodB: YearMonth,
    ): OperationalPeriodCounts
}
