package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.CreateForumQuestion
import com.groovycow.misionessecundarias.domain.model.MissionForumQuestion

interface MissionForumRepository {
    suspend fun getQuestions(missionId: String): List<MissionForumQuestion>

    suspend fun createQuestion(
        question: CreateForumQuestion
    ): MissionForumQuestion
}
