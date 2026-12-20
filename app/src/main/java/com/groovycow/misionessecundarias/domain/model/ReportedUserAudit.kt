package com.groovycow.misionessecundarias.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Campos públicos del perfil expuestos al moderador durante una auditoría. */
@Serializable
data class ReportedUserProfile(
    val id: String,
    @SerialName("full_name") val fullName: String? = null,
    val nickname: String? = null,
    val description: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

/** Denuncia recibida por el usuario investigado. */
@Serializable
data class ReceivedUserReport(
    val id: String,
    val reason: String,
    val details: String? = null,
    val status: String,
    val priority: String,
    @SerialName("created_at") val createdAt: String? = null,
)

/** Antecedente de una acción de moderación registrada para el usuario. */
@Serializable
data class ModerationSanction(
    val id: String,
    @SerialName("sanction_type") val sanctionType: String,
    val reason: String,
    val status: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("ends_at") val endsAt: String? = null,
)

data class ReportedUserAudit(
    val profile: ReportedUserProfile,
    val reports: List<ReceivedUserReport>,
    val sanctions: List<ModerationSanction>,
)
