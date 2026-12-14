package com.groovycow.misionessecundarias.domain.model

/** Totales de misiones por estado actual y reportes recibidos para moderación. */
data class PublicationMetrics(
    val publishedMissions: Long,
    val completedMissions: Long,
    val activeMissions: Long,
    val receivedReports: Long,
)
