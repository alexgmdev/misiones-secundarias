package com.groovycow.misionessecundarias.domain.model

/** Conteos consolidados de misiones y usuarios para cada mes solicitado. */
data class OperationalPeriodCounts(
    val missionsA: Long,
    val missionsB: Long,
    val usersA: Long,
    val usersB: Long,
)

/** Conteos de un indicador y su variación porcentual respecto a A. */
data class MetricComparison(
    val countA: Long,
    val countB: Long,
    val percentageChange: Double?,
)

/** Comparación de los dos indicadores de la HU-097. */
data class OperationalMetricsComparison(
    val missions: MetricComparison,
    val users: MetricComparison,
)
