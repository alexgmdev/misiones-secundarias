package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.CreateForumReply
import com.groovycow.misionessecundarias.domain.model.MissionForumReply

interface MissionForumReplyRepository {
    suspend fun getReplies(questionId: String): List<MissionForumReply>

    suspend fun createReply(reply: CreateForumReply): MissionForumReply
}
