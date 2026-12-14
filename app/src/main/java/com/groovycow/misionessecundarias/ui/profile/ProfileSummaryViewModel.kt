package com.groovycow.misionessecundarias.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.AvatarId
import com.groovycow.misionessecundarias.domain.model.PlayerProgress
import com.groovycow.misionessecundarias.domain.usecase.GetMyProfileUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyProgressUseCase
import com.groovycow.misionessecundarias.domain.usecase.MarkXpSeenUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Resumen del perfil para el saludo del menú principal.
 *
 * @property nickname Apodo del usuario, o null si no se ha cargado.
 * @property avatarId Avatar elegido, o null.
 * @property photoUrl URL de la foto de perfil, o null.
 * @property progress Progreso de XP; [PlayerProgress.EMPTY] (Nivel 1) si aún no carga o falla.
 */
data class ProfileSummaryUiState(
    val nickname: String? = null,
    val avatarId: AvatarId? = null,
    val photoUrl: String? = null,
    val progress: PlayerProgress = PlayerProgress.EMPTY,
)

/**
 * ViewModel del saludo del menú: expone nickname, avatar y foto y se refresca al entrar al menú (D15).
 *
 * @param getMyProfile Caso de uso que obtiene el perfil del usuario autenticado.
 * @param getMyProgress Caso de uso que obtiene el progreso de XP.
 * @param markXpSeen Caso de uso que marca la XP como vista tras la animación.
 */
class ProfileSummaryViewModel(
    private val getMyProfile: GetMyProfileUseCase,
    private val getMyProgress: GetMyProgressUseCase,
    private val markXpSeen: MarkXpSeenUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ProfileSummaryUiState())

    /** Resumen observable del perfil. */
    val uiState: StateFlow<ProfileSummaryUiState> = _uiState.asStateFlow()

    /**
     * Vuelve a consultar perfil y progreso; si alguno falla conserva el último valor cargado
     * (Nivel 1 si el progreso nunca cargó).
     */
    fun refresh() {
        viewModelScope.launch {
            getMyProfile().onSuccess { profile ->
                _uiState.update { it.copy(nickname = profile.nickname, avatarId = profile.avatarId, photoUrl = profile.photoUrl) }
            }
        }
        viewModelScope.launch {
            getMyProgress().onSuccess { progress -> _uiState.update { it.copy(progress = progress) } }
        }
    }

    /** Marca la XP hasta [xpTotal] como vista; falla en silencio y entonces la animación podrá repetirse. */
    fun markXpSeen(xpTotal: Int) {
        viewModelScope.launch {
            markXpSeen.invoke(xpTotal).onSuccess {
                _uiState.update { it.copy(progress = it.progress.copy(unseenXpBefore = null)) }
            }
        }
    }
}
