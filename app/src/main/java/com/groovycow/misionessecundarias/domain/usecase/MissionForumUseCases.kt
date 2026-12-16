package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.CreateForumQuestion
import com.groovycow.misionessecundarias.domain.model.MissionForumQuestion
import com.groovycow.misionessecundarias.domain.repository.MissionForumRepository
import com.groovycow.misionessecundarias.domain.repository.UserBlockRepository

class GetMissionForumQuestionsUseCase(
    private val repository: MissionForumRepository,
    private val blocks: UserBlockRepository? = null,
) {
    suspend operator fun invoke(missionId: String): List<MissionForumQuestion> {
        require(missionId.isNotBlank()) {
            "La misión no es válida."
        }

        val hidden = blocks.hiddenUserIds()
        return repository.getQuestions(missionId).filterNot { it.authorId in hidden }
    }
}

class CreateMissionForumQuestionUseCase(
    private val repository: MissionForumRepository,
) {
    suspend operator fun invoke(question: CreateForumQuestion): MissionForumQuestion {
        val title = question.title.trim()
        val content = question.content.trim()

        require(question.missionId.isNotBlank()) {
            "La misión no es válida."
        }
        require(title.length in 5..120) {
            "El título debe tener entre 5 y 120 caracteres."
        }
        require(content.length in 10..2000) {
            "La pregunta debe tener entre 10 y 2000 caracteres."
        }

        return repository.createQuestion(
            question.copy(
                title = title,
                content = content,
            ),
        )
    }
}
