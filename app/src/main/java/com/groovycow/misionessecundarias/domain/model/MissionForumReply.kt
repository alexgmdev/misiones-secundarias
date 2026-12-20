package com.groovycow.misionessecundarias.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MissionForumReply(
    val id: String,
    @SerialName("question_id")
    val questionId: String,
    @SerialName("author_id")
    val authorId: String,
    val content: String,
    @SerialName("created_at")
    val createdAt: String,
    val author: ForumReplyAuthor? = null,
)

@Serializable
data class ForumReplyAuthor(
    val nickname: String? = null,
    @SerialName("full_name")
    val fullName: String? = null,
)

data class CreateForumReply(
    val questionId: String,
    val content: String,
)
