package com.groovycow.misionessecundarias.domain.model

data class OwnMissionStrike(
    val id: String,
    val missionTitle: String?,
    val reason: String,
    val assignedAt: String,
    val appeal: MissionStrikeAppeal? = null,
)

data class MissionStrikeAppeal(
    val justification: String,
    val submittedAt: String,
)
