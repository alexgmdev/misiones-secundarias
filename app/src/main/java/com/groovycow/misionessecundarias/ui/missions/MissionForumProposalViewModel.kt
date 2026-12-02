package com.groovycow.misionessecundarias.ui.missions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.CastForumVote
import com.groovycow.misionessecundarias.domain.model.CreateForumProposal
import com.groovycow.misionessecundarias.domain.model.MissionForumProposal
import com.groovycow.misionessecundarias.domain.usecase.CreateMissionForumProposalUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionForumProposalsUseCase
import com.groovycow.misionessecundarias.domain.usecase.VoteOnMissionForumProposalUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MissionForumProposalUiState(
    val isLoading: Boolean = false,
    val isCreating: Boolean = false,
    val votingProposalId: String? = null,
    val proposals: List<MissionForumProposal> = emptyList(),
    val error: String? = null,
    val successMessage: String? = null,
)

class MissionForumProposalViewModel(
    private val getProposals: GetMissionForumProposalsUseCase,
    private val createProposal: CreateMissionForumProposalUseCase,
    private val voteOnProposal: VoteOnMissionForumProposalUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MissionForumProposalUiState())
    val uiState: StateFlow<MissionForumProposalUiState> = _uiState.asStateFlow()

    fun loadProposals(missionId: String) {
        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(
                    isLoading = true,
                    error = null,
                )

            try {
                val proposals = getProposals(missionId)
                _uiState.value =
                    _uiState.value.copy(
                        isLoading = false,
                        proposals = proposals,
                    )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        isLoading = false,
                        error =
                            exception.message
                                ?: "No fue posible cargar las propuestas.",
                    )
            }
        }
    }

    fun publishProposal(proposal: CreateForumProposal) {
        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(
                    isCreating = true,
                    error = null,
                    successMessage = null,
                )

            try {
                val created = createProposal(proposal)
                _uiState.value =
                    _uiState.value.copy(
                        isCreating = false,
                        proposals = listOf(created) + _uiState.value.proposals,
                        successMessage = "Propuesta publicada correctamente.",
                    )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        isCreating = false,
                        error =
                            exception.message
                                ?: "No fue posible publicar la propuesta.",
                    )
            }
        }
    }

    fun vote(
        proposalId: String,
        voteFor: Boolean,
    ) {
        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(
                    votingProposalId = proposalId,
                    error = null,
                    successMessage = null,
                )

            try {
                voteOnProposal(
                    CastForumVote(
                        proposalId = proposalId,
                        voteFor = voteFor,
                    ),
                )

                val updated =
                    _uiState.value.proposals.map { proposal ->
                        if (proposal.id == proposalId) {
                            proposal.copy(
                                votesFor = proposal.votesFor + if (voteFor) 1 else 0,
                                votesAgainst = proposal.votesAgainst + if (voteFor) 0 else 1,
                                myVote = voteFor,
                            )
                        } else {
                            proposal
                        }
                    }

                _uiState.value =
                    _uiState.value.copy(
                        votingProposalId = null,
                        proposals = updated,
                        successMessage = "Tu voto fue registrado.",
                    )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        votingProposalId = null,
                        error =
                            exception.message
                                ?: "No fue posible registrar el voto.",
                    )
            }
        }
    }
}
