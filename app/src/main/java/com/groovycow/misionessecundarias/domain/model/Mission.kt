package com.groovycow.misionessecundarias.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Mission(
    val id: String,
    @SerialName("publisher_id") val publisherId: String,
    val title: String,
    val description: String,
    val category: String? = null,
    val requirements: String? = null,
    val modality: String,
    @SerialName("date_time") val dateTime: String,
    val location: String? = null,
    @SerialName("meeting_point") val meetingPoint: String? = null,
    val reward: String? = null,
    @SerialName("max_participants") val maxParticipants: Int,
    val status: String,
    /** Comportamiento al completar el cupo: cerrar o lista de espera (HU-037). */
    @SerialName("capacity_policy") val capacityPolicy: String = "cerrar",
    @SerialName("moderation_hidden") val moderationHidden: Boolean = false,
    @SerialName("profiles") val publisherProfile: PublisherProfile? = null,
)

@Serializable
data class PublisherProfile(
    @SerialName("full_name") val fullName: String,
)
