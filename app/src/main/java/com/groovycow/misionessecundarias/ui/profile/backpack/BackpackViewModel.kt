package com.groovycow.misionessecundarias.ui.profile.backpack

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.AvatarId
import com.groovycow.misionessecundarias.domain.model.CollectibleFrame
import com.groovycow.misionessecundarias.domain.model.PlayerProgress
import com.groovycow.misionessecundarias.domain.usecase.EquipFrameUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyProfileUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyProgressUseCase
import com.groovycow.misionessecundarias.domain.usecase.UnequipFrameUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Tarjeta de un marco en la Mochila.
 *
 * @property frame Marco que representa.
 * @property unlocked `true` si el nivel del usuario alcanza para usarlo.
 * @property equipped `true` si es el marco equipado.
 */
data class FrameSlot(
    val frame: CollectibleFrame,
    val unlocked: Boolean,
    val equipped: Boolean,
) {
    /** Texto de requisito que se muestra en los marcos bloqueados. */
    val lockedLabel: String get() = "Se desbloquea en el nivel ${frame.requiredLevel}"
}

/**
 * Estado de la Mochila.
 *
 * @property progress Progreso del usuario ([PlayerProgress.EMPTY] mientras no carga).
 * @property isLoading `true` mientras se consulta el progreso.
 * @property loadError Mensaje de error de la carga (con opción de reintentar), o null.
 * @property actionError Mensaje de error al equipar o desequipar, o null.
 * @property message Aviso de éxito ("Marco equipado"), o null.
 * @property avatarId Avatar propio para la vista previa, o null.
 * @property photoUrl Foto propia para la vista previa, o null.
 */
data class BackpackUiState(
    val progress: PlayerProgress = PlayerProgress.EMPTY,
    val isLoading: Boolean = false,
    val loadError: String? = null,
    val actionError: String? = null,
    val message: String? = null,
    val avatarId: AvatarId? = null,
    val photoUrl: String? = null,
) {
    /** Los cinco marcos con su estado de bloqueo y equipado. */
    val frames: List<FrameSlot>
        get() =
            CollectibleFrame.entries.map {
                FrameSlot(it, unlocked = progress.isUnlocked(it), equipped = progress.equippedFrame == it)
            }
}

/**
 * ViewModel de la Mochila: lista los marcos y permite equipar o desequipar.
 * El menú vuelve a consultar el progreso al entrar, por lo que el avatar del menú se actualiza solo.
 */
class BackpackViewModel(
    private val getMyProfile: GetMyProfileUseCase,
    private val getMyProgress: GetMyProgressUseCase,
    private val equipFrame: EquipFrameUseCase,
    private val unequipFrame: UnequipFrameUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(BackpackUiState())

    /** Estado observable de la pantalla. */
    val uiState: StateFlow<BackpackUiState> = _uiState.asStateFlow()

    /** Carga (o recarga) el progreso. */
    fun load() {
        _uiState.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            getMyProfile().onSuccess { profile ->
                _uiState.update { it.copy(avatarId = profile.avatarId, photoUrl = profile.photoUrl) }
            }
            getMyProgress()
                .onSuccess { progress -> _uiState.update { it.copy(progress = progress, isLoading = false) } }
                .onFailure { error -> _uiState.update { it.copy(isLoading = false, loadError = error.message ?: GENERIC_ERROR) } }
        }
    }

    /** Reintenta la carga tras un error. */
    fun retry() = load()

    /** Equipa [frame]; si está bloqueado o falla, expone el error sin cambiar el marco. */
    fun equip(frame: CollectibleFrame) {
        viewModelScope.launch {
            equipFrame(_uiState.value.progress, frame)
                .onSuccess {
                    _uiState.update { it.copy(progress = it.progress.copy(equippedFrame = frame), message = "Marco equipado") }
                }
                .onFailure { error -> _uiState.update { it.copy(actionError = error.message ?: GENERIC_ERROR) } }
        }
    }

    /** Retira el marco equipado. */
    fun unequip() {
        viewModelScope.launch {
            unequipFrame()
                .onSuccess {
                    _uiState.update { it.copy(progress = it.progress.copy(equippedFrame = null), message = "Marco retirado") }
                }
                .onFailure { error -> _uiState.update { it.copy(actionError = error.message ?: GENERIC_ERROR) } }
        }
    }

    /** Cierra el diálogo de error. */
    fun dismissError() = _uiState.update { it.copy(actionError = null) }

    /** Cierra el aviso de éxito. */
    fun dismissMessage() = _uiState.update { it.copy(message = null) }

    private companion object {
        const val GENERIC_ERROR = "No se pudo completar la acción"
    }
}
