package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.CreateForumReply
import com.groovycow.misionessecundarias.domain.model.MissionForumReply
import com.groovycow.misionessecundarias.domain.repository.MissionForumReplyRepository

class GetMissionForumRepliesUseCase(
    private val repository: MissionForumReplyRepository,
) {
    suspend operator fun invoke(questionId: String): List<MissionForumReply> {
        require(questionId.isNotBlank()) {
            "La pregunta no es válida."
        }

        return repository.getReplies(questionId)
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
