package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.UserNotification

interface UserNotificationRepository {
    suspend fun getMyNotifications(): List<UserNotification>

    suspend fun markAsRead(notificationId: String)
}
