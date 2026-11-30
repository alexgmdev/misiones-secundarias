package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.UserNotificationRepository
import kotlin.coroutines.cancellation.CancellationException

class MarkNotificationReadUseCase(
    private val repository: UserNotificationRepository,
) {
    suspend operator fun invoke(notificationId: String): Result<Unit> =
        try {
            repository.markAsRead(notificationId)
            Result.success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
