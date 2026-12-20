package com.groovycow.misionessecundarias.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PostMissionSummary(
    @SerialName("mission_title") val missionTitle: String,
    @SerialName("duration_seconds") val durationSeconds: Long? = null,
)
