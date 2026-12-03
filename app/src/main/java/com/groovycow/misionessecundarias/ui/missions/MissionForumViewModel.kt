package com.groovycow.misionessecundarias.ui.missions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.CreateForumQuestion
import com.groovycow.misionessecundarias.domain.model.MissionForumQuestion
import com.groovycow.misionessecundarias.domain.usecase.CreateMissionForumQuestionUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionForumQuestionsUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MissionForumUiState(
    val isLoading: Boolean = false,
    val isCreating: Boolean = false,
    val questions: List<MissionForumQuestion> = emptyList(),
    val error: String? = null,
    val successMessage: String? = null,
)

class MissionForumViewModel(
    private val getQuestions: GetMissionForumQuestionsUseCase,
    private val createQuestion: CreateMissionForumQuestionUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MissionForumUiState())
    val uiState: StateFlow<MissionForumUiState> = _uiState.asStateFlow()

    fun loadQuestions(missionId: String) {
        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(
                    isLoading = true,
                    error = null,
                    successMessage = null,
                )

            try {
                val questions = getQuestions(missionId)
                _uiState.value =
                    _uiState.value.copy(
                        isLoading = false,
                        questions = questions,
                    )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        isLoading = false,
                        error = exception.message ?: "No fue posible cargar las preguntas.",
                    )
            }
        }
    }

    fun publishQuestion(
        missionId: String,
        title: String,
        content: String,
    ) {
        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(
                    isCreating = true,
                    error = null,
                    successMessage = null,
                )

            try {
                val question =
                    createQuestion(
                        CreateForumQuestion(
                            missionId = missionId,
                            title = title,
                            content = content,
                        ),
                    )

                _uiState.value =
                    _uiState.value.copy(
                        isCreating = false,
                        questions = listOf(question) + _uiState.value.questions,
                        successMessage = "Pregunta publicada correctamente.",
                    )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        isCreating = false,
                        error = exception.message ?: "No fue posible publicar la pregunta.",
                    )
            }
        }
    }

    fun clearMessages() {
        _uiState.value =
            _uiState.value.copy(
                error = null,
                successMessage = null,
            )
    }
}
