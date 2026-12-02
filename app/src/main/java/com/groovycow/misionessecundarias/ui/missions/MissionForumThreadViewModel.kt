package com.groovycow.misionessecundarias.ui.missions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.CreateForumReply
import com.groovycow.misionessecundarias.domain.model.MissionForumReply
import com.groovycow.misionessecundarias.domain.usecase.CreateMissionForumReplyUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionForumRepliesUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MissionForumThreadUiState(
    val isLoading: Boolean = false,
    val isSending: Boolean = false,
    val replies: List<MissionForumReply> = emptyList(),
    val error: String? = null,
    val successMessage: String? = null,
)

class MissionForumThreadViewModel(
    private val getReplies: GetMissionForumRepliesUseCase,
    private val createReply: CreateMissionForumReplyUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MissionForumThreadUiState())
    val uiState: StateFlow<MissionForumThreadUiState> = _uiState.asStateFlow()

    fun loadReplies(questionId: String) {
        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(
                    isLoading = true,
                    error = null,
                )

            try {
                val replies = getReplies(questionId)
                _uiState.value =
                    _uiState.value.copy(
                        isLoading = false,
                        replies = replies,
                    )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        isLoading = false,
                        error = exception.message ?: "No fue posible cargar las respuestas.",
                    )
            }
        }
    }

    fun publishReply(
        questionId: String,
        content: String,
    ) {
        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(
                    isSending = true,
                    error = null,
                    successMessage = null,
                )

            try {
                val reply =
                    createReply(
                        CreateForumReply(
                            questionId = questionId,
                            content = content,
                        ),
                    )

                _uiState.value =
                    _uiState.value.copy(
                        isSending = false,
                        replies = _uiState.value.replies + reply,
                        successMessage = "Respuesta publicada correctamente.",
                    )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        isSending = false,
                        error =
                            exception.message
                                ?: "No fue posible publicar la respuesta.",
                    )
            }
        }
    }
}
