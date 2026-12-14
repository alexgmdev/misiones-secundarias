package com.groovycow.misionessecundarias.domain.model

/** Conteo global y grupos devueltos por la consulta de categorías. */
data class MissionCategoryDistribution(
    val total: Long,
    val categories: List<MissionCategoryCount>,
)

/** Una categoría agrupada. Una categoría nula representa misiones sin categoría. */
data class MissionCategoryCount(
    val category: String?,
    val count: Long,
)

/** Cantidad y proporción de una categoría dentro del total global. */
data class MissionCategoryShare(
    val category: String?,
    val count: Long,
    val share: Double,
)
