package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.AccountAppeal
import com.groovycow.misionessecundarias.domain.repository.AppealRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
private data class AccountAppealRow(
    val id: String,
    @SerialName("user_id") val userId: String,
    val nickname: String,
    val reason: String,
    val status: String,
    @SerialName("created_at") val createdAt: String,
    val cause: String? = null,
    val response: String? = null,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
)

/** Implementación con los RPC `get_account_appeals` y `resolve_account_appeal`. */
class AppealRepositoryImpl(private val supabase: SupabaseClient) : AppealRepository {
    override suspend fun getAppeals(): List<AccountAppeal> =
        withContext(Dispatchers.IO) {
            try {
                supabase.postgrest.rpc("get_account_appeals").decodeList<AccountAppealRow>().map {
                    AccountAppeal(it.id, it.userId, it.nickname, it.reason, it.status, it.createdAt, it.cause, it.response, it.reviewedAt)
                }
            } catch (exception: RestException) {
                throw AppealErrorMapper.map("${exception.error} ${exception.description.orEmpty()}", exception)
            }
        }

    override suspend fun resolve(
        appealId: String,
        approve: Boolean,
        response: String?,
    ) {
        withContext(Dispatchers.IO) {
            try {
                supabase.postgrest.rpc(
                    "resolve_account_appeal",
                    buildJsonObject {
                        put("p_appeal_id", appealId)
                        put("p_approve", approve)
                        put("p_response", response)
                    },
                )
            } catch (exception: RestException) {
                throw AppealErrorMapper.map("${exception.error} ${exception.description.orEmpty()}", exception)
            }
        }
    }
}
