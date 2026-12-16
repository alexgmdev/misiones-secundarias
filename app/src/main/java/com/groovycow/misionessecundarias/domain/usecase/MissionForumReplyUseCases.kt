package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.CreateForumReply
import com.groovycow.misionessecundarias.domain.model.MissionForumReply
import com.groovycow.misionessecundarias.domain.repository.MissionForumReplyRepository
import com.groovycow.misionessecundarias.domain.repository.UserBlockRepository

class GetMissionForumRepliesUseCase(
    private val repository: MissionForumReplyRepository,
    private val blocks: UserBlockRepository? = null,
) {
    suspend operator fun invoke(questionId: String): List<MissionForumReply> {
        require(questionId.isNotBlank()) {
            "La pregunta no es válida."
        }

        val hidden = blocks.hiddenUserIds()
        return repository.getReplies(questionId).filterNot { it.authorId in hidden }
    }
}

class CreateMissionForumReplyUseCase(
    private val repository: MissionForumReplyRepository,
) {
    suspend operator fun invoke(reply: CreateForumReply): MissionForumReply {
        val content = reply.content.trim()

        require(reply.questionId.isNotBlank()) {
            "La pregunta no es válida."
        }

        require(content.length in 1..2000) {
            "La respuesta debe tener entre 1 y 2000 caracteres."
        }

        return repository.createReply(
            reply.copy(content = content),
        )
    }
}
