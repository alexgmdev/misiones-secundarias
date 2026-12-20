package com.groovycow.misionessecundarias.ui.missions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.ApplicantPublicProfile
import com.groovycow.misionessecundarias.domain.model.PublicProgress
import com.groovycow.misionessecundarias.domain.usecase.GetApplicantPublicProfileUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPublicProgressUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PublicProfileUiState(
    val isLoading: Boolean = false,
    val profile: ApplicantPublicProfile? = null,
    val error: String? = null,
    val progress: PublicProgress? = null,
)

class PublicProfileViewModel(
    private val getPublicProfile: GetApplicantPublicProfileUseCase,
    private val getPublicProgress: GetPublicProgressUseCase? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(PublicProfileUiState())
    val uiState: StateFlow<PublicProfileUiState> = _uiState.asStateFlow()

    fun loadProfile(userId: String) {
        viewModelScope.launch {
            _uiState.value = PublicProfileUiState(isLoading = true)

            getPublicProfile(userId).fold(
                onSuccess = { profile ->
                    val progress = getPublicProgress?.invoke(listOf(userId))?.getOrNull()?.get(userId)
                    _uiState.value =
                        PublicProfileUiState(
                            profile = profile,
                            progress = progress,
                            error =
                                if (profile == null) {
                                    "No se encontró el perfil."
                                } else {
                                    null
                                },
                        )
                },
                onFailure = {
                    _uiState.value =
                        PublicProfileUiState(
                            error = "No fue posible consultar el perfil público.",
                        )
                },
            )
        }
    }
}
