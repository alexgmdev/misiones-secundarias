package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.repository.SupportTicketRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupportTicketRepositoryImpl(
    private val supabase: SupabaseClient,
) : SupportTicketRepository {
    override suspend fun submitTicket(
        category: String,
        subject: String,
        message: String,
    ): Result<String> =
        runCatching {
            supabase.postgrest.rpc(
                "submit_support_ticket",
                buildJsonObject {
                    put("p_category", category)
                    put("p_subject", subject)
                    put("p_message", message)
                },
            ).decodeAs<String>()
        }
}
