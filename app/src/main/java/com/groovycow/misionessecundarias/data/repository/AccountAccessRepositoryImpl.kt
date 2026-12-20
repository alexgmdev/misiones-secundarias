package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.MyAppeal
import com.groovycow.misionessecundarias.domain.repository.AccountAccessRepository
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
private data class MyAppealRow(
    val status: String,
    val reason: String,
    val response: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
)

class AccountAccessRepositoryImpl(private val supabase: SupabaseClient) : AccountAccessRepository {
    override suspend fun getMyAccountStatus(): String =
        withContext(Dispatchers.IO) {
            supabase.postgrest.rpc("get_my_account_status").decodeAs<String>()
        }

    override suspend fun deactivateMyAccount() {
        withContext(Dispatchers.IO) {
            try {
                supabase.postgrest.rpc("deactivate_my_account").decodeAs<Boolean>()
            } catch (exception: RestException) {
                throw AccountDeactivationErrorMapper.map("${exception.error} ${exception.description.orEmpty()}", exception)
            }
        }
    }

    override suspend fun submitAppeal(reason: String) {
        withContext(Dispatchers.IO) {
            try {
                supabase.postgrest
                    .rpc("submit_account_appeal", buildJsonObject { put("p_reason", reason.trim()) })
                    .decodeAs<Boolean>()
            } catch (exception: RestException) {
                throw AppealErrorMapper.map("${exception.error} ${exception.description.orEmpty()}", exception)
            }
        }
    }

    override suspend fun getMyAppeal(): MyAppeal? =
        withContext(Dispatchers.IO) {
            supabase.postgrest.rpc("get_my_account_appeal")
                .decodeList<MyAppealRow>()
                .firstOrNull()
                ?.let { MyAppeal(it.status, it.reason, it.response, it.createdAt, it.reviewedAt) }
        }
}
