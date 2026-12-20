package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.UserNotification
import com.groovycow.misionessecundarias.domain.repository.UserNotificationRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant

class UserNotificationRepositoryImpl(
    private val supabase: SupabaseClient,
) : UserNotificationRepository {
    override suspend fun getMyNotifications(): List<UserNotification> =
        withContext(Dispatchers.IO) {
            val userId = authenticatedUserId()
            supabase.from("user_notifications")
                .select(columns = Columns.raw("id,title,message,created_at,read_at,source_report_id")) {
                    filter { eq("user_id", userId) }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<UserNotification>()
        }

    override suspend fun markAsRead(notificationId: String) {
        withContext(Dispatchers.IO) {
            val userId = authenticatedUserId()
            supabase.from("user_notifications")
                .update({ set("read_at", Instant.now().toString()) }) {
                    filter {
                        eq("id", notificationId)
                        eq("user_id", userId)
                    }
                }
        }
    }

    private fun authenticatedUserId(): String =
        supabase.auth.currentUserOrNull()?.id ?: error("Se requiere una sesión activa para consultar notificaciones.")
}
