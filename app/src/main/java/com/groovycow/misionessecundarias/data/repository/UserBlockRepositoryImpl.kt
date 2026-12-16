package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.repository.UserBlockRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class UserBlockRepositoryImpl(
    private val supabase: SupabaseClient,
) : UserBlockRepository {
    override suspend fun blockUser(userId: String): Result<Unit> =
        runCatching {
            supabase.postgrest.rpc(
                "block_user",
                buildJsonObject {
                    put("p_blocked_user_id", userId)
                },
            )
        }

    override suspend fun unblockUser(userId: String): Result<Unit> =
        runCatching {
            supabase.postgrest.rpc(
                "unblock_user",
                buildJsonObject {
                    put("p_blocked_user_id", userId)
                },
            )
        }

    override suspend fun isUserBlocked(userId: String): Result<Boolean> =
        runCatching {
            supabase.postgrest.rpc(
                "is_user_blocked",
                buildJsonObject {
                    put("p_user_id", userId)
                },
            ).decodeAs<Boolean>()
        }
}
