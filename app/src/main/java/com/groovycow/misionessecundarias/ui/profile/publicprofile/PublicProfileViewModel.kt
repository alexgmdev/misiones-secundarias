package com.groovycow.misionessecundarias.ui.profile.publicprofile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.ProfileError
import com.groovycow.misionessecundarias.domain.model.ProfileException
import com.groovycow.misionessecundarias.domain.model.PublicProfile
import com.groovycow.misionessecundarias.domain.repository.UserBlockRepository
import com.groovycow.misionessecundarias.domain.usecase.BlockUserUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetCurrentUserIdUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPublicProfileUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PublicProfileUiState(
    val profile: PublicProfile? = null,
    val isLoading: Boolean = false,
    val error: ProfileError? = null,
    val isOwnProfile: Boolean = false,
    val isBlocking: Boolean = false,
    val isBlocked: Boolean = false,
    val blockError: String? = null,
    val blockCompleted: Boolean = false,
)

class PublicProfileViewModel(
    private val getPublicProfile: GetPublicProfileUseCase,
    private val getCurrentUserId: GetCurrentUserIdUseCase,
    private val blockUser: BlockUserUseCase,
    private val userBlockRepository: UserBlockRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(PublicProfileUiState())
    val uiState: StateFlow<PublicProfileUiState> = _uiState.asStateFlow()

    private var currentUserId: String? = null

    fun load(userId: String) {
        if (userId == currentUserId && _uiState.value.error == null) return
        fetch(userId)
    }

    fun retry() {
        currentUserId?.let { fetch(it) }
    }

    private fun fetch(userId: String) {
        currentUserId = userId
        _uiState.value = PublicProfileUiState(isLoading = true)

        viewModelScope.launch {
            val ownProfile = userId == getCurrentUserId()

            getPublicProfile(userId)
                .onSuccess { profile ->
                    val blocked =
                        if (ownProfile) {
                            false
                        } else {
                            userBlockRepository.isUserBlocked(userId).getOrDefault(false)
                        }

                    _uiState.value =
                        PublicProfileUiState(
                            profile = profile,
                            isOwnProfile = ownProfile,
                            isBlocked = blocked,
                        )
                }
                .onFailure { throwable ->
                    val error =
                        (throwable as? ProfileException)?.error
                            ?: ProfileError.ServerError
                    _uiState.value = PublicProfileUiState(error = error)
                }
        }
    }

    fun blockCurrentUser() {
        val userId = currentUserId ?: return
        if (_uiState.value.isOwnProfile || _uiState.value.isBlocking) return

        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(
                    isBlocking = true,
                    blockError = null,
                    blockCompleted = false,
                )

            blockUser(userId)
                .onSuccess {
                    _uiState.value =
                        _uiState.value.copy(
                            isBlocking = false,
                            isBlocked = true,
                            blockCompleted = true,
                        )
                }
                .onFailure { error ->
                    _uiState.value =
                        _uiState.value.copy(
                            isBlocking = false,
                            blockError = error.message ?: "No se pudo bloquear al usuario.",
                        )
                }
        }
    }

    fun unblockCurrentUser() {
        val userId = currentUserId ?: return

        viewModelScope.launch {
            userBlockRepository.unblockUser(userId)
                .onSuccess {
                    _uiState.value =
                        _uiState.value.copy(
                            isBlocked = false,
                            blockCompleted = false,
                            blockError = null,
                        )
                }
                .onFailure { error ->
                    _uiState.value =
                        _uiState.value.copy(
                            blockError = error.message ?: "No se pudo desbloquear al usuario.",
                        )
                }
        }
    }

    fun clearBlockResult() {
        _uiState.value =
            _uiState.value.copy(
                blockCompleted = false,
                blockError = null,
            )
    }
}
