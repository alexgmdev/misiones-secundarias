package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.UserNotification
import com.groovycow.misionessecundarias.domain.repository.UserNotificationRepository
import kotlin.coroutines.cancellation.CancellationException

class GetMyNotificationsUseCase(
    private val repository: UserNotificationRepository,
) {
    suspend operator fun invoke(): Result<List<UserNotification>> =
        try {
            Result.success(repository.getMyNotifications())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
