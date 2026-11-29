package com.groovycow.misionessecundarias.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.UserNotification
import com.groovycow.misionessecundarias.domain.usecase.GetMyNotificationsUseCase
import com.groovycow.misionessecundarias.domain.usecase.MarkNotificationReadUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant

sealed interface NotificationsUiState {
    data object Loading : NotificationsUiState

    data class Success(val notifications: List<UserNotification>) : NotificationsUiState

    data object Error : NotificationsUiState
}

class NotificationsViewModel(
    private val getNotifications: GetMyNotificationsUseCase,
    private val markNotificationRead: MarkNotificationReadUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow<NotificationsUiState>(NotificationsUiState.Loading)
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    fun load() {
        _uiState.value = NotificationsUiState.Loading
        viewModelScope.launch {
            getNotifications().fold(
                onSuccess = { _uiState.value = NotificationsUiState.Success(it) },
                onFailure = { _uiState.value = NotificationsUiState.Error },
            )
        }
    }

    fun markAsRead(notification: UserNotification) {
        val state = _uiState.value as? NotificationsUiState.Success ?: return
        if (notification.readAt != null) return
        viewModelScope.launch {
            markNotificationRead(notification.id).onSuccess {
                _uiState.value =
                    NotificationsUiState.Success(
                        state.notifications.map { current ->
                            if (current.id == notification.id) current.copy(readAt = Instant.now().toString()) else current
                        },
                    )
            }
        }
    }
}
