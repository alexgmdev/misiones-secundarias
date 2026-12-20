package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.CreateForumReply
import com.groovycow.misionessecundarias.domain.model.MissionForumReply
import com.groovycow.misionessecundarias.domain.repository.MissionForumReplyRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

class MissionForumReplyRepositoryImpl(
    private val supabase: SupabaseClient,
) : MissionForumReplyRepository {
    override suspend fun getReplies(questionId: String): List<MissionForumReply> {
        return supabase
            .from("mission_forum_replies")
            .select(
                columns =
                    Columns.raw(
                        "id,question_id,author_id,content,created_at," +
                            "author:profiles!mission_forum_replies_author_id_fkey(nickname,full_name)",
                    ),
            ) {
                filter {
                    eq("question_id", questionId)
                }
            }
            .decodeList<MissionForumReply>()
            .sortedBy { it.createdAt }
    }

    override suspend fun createReply(reply: CreateForumReply): MissionForumReply {
        val userId =
            supabase.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("No hay una sesión autenticada.")

        return supabase
            .from("mission_forum_replies")
            .insert(
                NewForumReply(
                    questionId = reply.questionId,
                    authorId = userId,
                    content = reply.content.trim(),
                ),
            ) {
                select(
                    columns =
                        Columns.raw(
                            "id,question_id,author_id,content,created_at",
                        ),
                )
            }
            .decodeSingle<MissionForumReply>()
    }

    @Serializable
    private data class NewForumReply(
        @SerialName("question_id")
        val questionId: String,
        @SerialName("author_id")
        val authorId: String,
        val content: String,
    )
}
