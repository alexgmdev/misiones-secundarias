package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.repository.AccountAccessRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class AccountAccessRepositoryImpl(private val supabase: SupabaseClient) : AccountAccessRepository {
    override suspend fun getMyAccountStatus(): String =
        withContext(Dispatchers.IO) {
            supabase.postgrest.rpc("get_my_account_status").decodeAs<String>()
        }

    override suspend fun submitAppeal(reason: String) {
        withContext(Dispatchers.IO) {
            supabase.postgrest
                .rpc("submit_account_appeal", buildJsonObject { put("p_reason", reason.trim()) })
                .decodeAs<Boolean>()
        }
    }
}
