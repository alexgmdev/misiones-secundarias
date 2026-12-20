package com.groovycow.misionessecundarias.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MissionForumQuestion(
    val id: String,
    @SerialName("mission_id")
    val missionId: String,
    @SerialName("author_id")
    val authorId: String,
    val title: String,
    val content: String,
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("last_interaction_at")
    val lastInteractionAt: String,
    @SerialName("author")
    val author: ForumQuestionAuthor? = null,
)

@Serializable
data class ForumQuestionAuthor(
    val nickname: String? = null,
    @SerialName("full_name")
    val fullName: String? = null,
)

data class CreateForumQuestion(
    val missionId: String,
    val title: String,
    val content: String,
)
