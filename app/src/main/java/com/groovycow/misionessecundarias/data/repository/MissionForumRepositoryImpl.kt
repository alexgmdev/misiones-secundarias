package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.CreateForumQuestion
import com.groovycow.misionessecundarias.domain.model.MissionForumQuestion
import com.groovycow.misionessecundarias.domain.repository.MissionForumRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

class MissionForumRepositoryImpl(
    private val supabase: SupabaseClient,
) : MissionForumRepository {
    override suspend fun getQuestions(missionId: String): List<MissionForumQuestion> {
        return supabase
            .from("mission_forum_questions")
            .select(
                columns =
                    Columns.raw(
                        "id,mission_id,author_id,title,content,created_at,last_interaction_at," +
                            "author:profiles!mission_forum_questions_author_id_fkey(nickname,full_name)",
                    ),
            ) {
                filter {
                    eq("mission_id", missionId)
                }
            }
            .decodeList<MissionForumQuestion>()
            .sortedByDescending { it.lastInteractionAt }
    }

    override suspend fun createQuestion(question: CreateForumQuestion): MissionForumQuestion {
        val userId =
            supabase.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("No hay una sesión autenticada.")

        return supabase
            .from("mission_forum_questions")
            .insert(
                NewForumQuestion(
                    missionId = question.missionId,
                    authorId = userId,
                    title = question.title.trim(),
                    content = question.content.trim(),
                ),
            ) {
                select(
                    columns =
                        Columns.raw(
                            "id,mission_id,author_id,title,content,created_at,last_interaction_at",
                        ),
                )
            }
            .decodeSingle<MissionForumQuestion>()
    }

    @Serializable
    private data class NewForumQuestion(
        @SerialName("mission_id")
        val missionId: String,
        @SerialName("author_id")
        val authorId: String,
        val title: String,
        val content: String,
    )
}
