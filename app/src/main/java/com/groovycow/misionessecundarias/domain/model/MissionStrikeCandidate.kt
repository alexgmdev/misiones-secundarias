package com.groovycow.misionessecundarias.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MissionStrikeCandidate(
    @SerialName("application_id") val applicationId: String,
    @SerialName("mission_started_at") val missionStartedAt: String? = null,
    @SerialName("declared_arrived_at") val declaredArrivedAt: String? = null,
    @SerialName("strike_id") val strikeId: String? = null,
    val eligible: Boolean,
)
