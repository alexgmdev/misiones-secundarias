package com.groovycow.misionessecundarias.ui.missions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.CreateForumProposal
import com.groovycow.misionessecundarias.domain.model.MissionForumProposal
import com.groovycow.misionessecundarias.domain.model.MissionForumQuestion
import org.koin.androidx.compose.koinViewModel

@Composable
fun MissionForumScreen(
    missionId: String,
    missionTitle: String,
    onBack: () -> Unit,
    viewModel: MissionForumViewModel = koinViewModel(),
    proposalViewModel: MissionForumProposalViewModel = koinViewModel(),
) {
    var selectedQuestion by remember { mutableStateOf<MissionForumQuestion?>(null) }

    if (selectedQuestion != null) {
        MissionForumThreadScreen(
            question = selectedQuestion!!,
            onBack = { selectedQuestion = null },
        )
        return
    }

    val uiState by viewModel.uiState.collectAsState()
    val proposalState by proposalViewModel.uiState.collectAsState()

    var questionTitle by remember { mutableStateOf("") }
    var questionContent by remember { mutableStateOf("") }

    var proposalTitle by remember { mutableStateOf("") }
    var proposalDescription by remember { mutableStateOf("") }
    var optionFor by remember { mutableStateOf("A favor") }
    var optionAgainst by remember { mutableStateOf("En contra") }

    LaunchedEffect(missionId) {
        viewModel.loadQuestions(missionId)
        proposalViewModel.loadProposals(missionId)
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack) {
                Text("Volver")
            }
            Text(
                text = "Foro de la misión",
                style = MaterialTheme.typography.titleLarge,
            )
        }

        Text(
            text = missionTitle,
            style = MaterialTheme.typography.titleMedium,
        )

        Spacer(modifier = Modifier.height(12.dp))

        MissionForumForms(
            questionTitle = questionTitle,
            questionContent = questionContent,
            onQuestionTitleChange = { questionTitle = it },
            onQuestionContentChange = { questionContent = it },
            isCreatingQuestion = uiState.isCreating,
            onPublishQuestion = {
                viewModel.publishQuestion(missionId, questionTitle, questionContent)
                questionTitle = ""
                questionContent = ""
            },
            proposalTitle = proposalTitle,
            proposalDescription = proposalDescription,
            optionFor = optionFor,
            optionAgainst = optionAgainst,
            onProposalTitleChange = { proposalTitle = it },
            onProposalDescriptionChange = { proposalDescription = it },
            onOptionForChange = { optionFor = it },
            onOptionAgainstChange = { optionAgainst = it },
            isCreatingProposal = proposalState.isCreating,
            onPublishProposal = {
                proposalViewModel.publishProposal(
                    CreateForumProposal(
                        missionId = missionId,
                        title = proposalTitle,
                        description = proposalDescription,
                        optionFor = optionFor,
                        optionAgainst = optionAgainst,
                    ),
                )
                proposalTitle = ""
                proposalDescription = ""
                optionFor = "A favor"
                optionAgainst = "En contra"
            },
        )

        uiState.error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
            )
        }

        proposalState.error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
            )
        }

        proposalState.successMessage?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {
            uiState.isLoading || proposalState.isLoading -> {
                CircularProgressIndicator()
            }

            else -> {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Text(
                            text = "Propuestas de votación",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    if (proposalState.proposals.isEmpty()) {
                        item {
                            Text("Todavía no hay propuestas de votación.")
                        }
                    }

                    items(
                        items = proposalState.proposals,
                        key = { "proposal_${it.id}" },
                    ) { proposal ->
                        MissionForumProposalCard(
                            proposal = proposal,
                            isVoting = proposalState.votingProposalId == proposal.id,
                            onVote = { voteFor ->
                                proposalViewModel.vote(proposal.id, voteFor)
                            },
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Preguntas del foro",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    if (uiState.questions.isEmpty()) {
                        item {
                            Text("Todavía no hay preguntas en este foro.")
                        }
                    }

                    items(
                        items = uiState.questions,
                        key = { "question_${it.id}" },
                    ) { question ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { selectedQuestion = question },
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                            ) {
                                Text(
                                    text = question.title,
                                    style = MaterialTheme.typography.titleMedium,
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(text = question.content)

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = "Publicado por: ${
                                        question.author?.nickname
                                            ?: question.author?.fullName
                                            ?: "Usuario"
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                )

                                Text(
                                    text = "Ver conversación",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissionForumForms(
    questionTitle: String,
    questionContent: String,
    onQuestionTitleChange: (String) -> Unit,
    onQuestionContentChange: (String) -> Unit,
    isCreatingQuestion: Boolean,
    onPublishQuestion: () -> Unit,
    proposalTitle: String,
    proposalDescription: String,
    optionFor: String,
    optionAgainst: String,
    onProposalTitleChange: (String) -> Unit,
    onProposalDescriptionChange: (String) -> Unit,
    onOptionForChange: (String) -> Unit,
    onOptionAgainstChange: (String) -> Unit,
    isCreatingProposal: Boolean,
    onPublishProposal: () -> Unit,
) {
    Text("Publicar una pregunta", style = MaterialTheme.typography.titleMedium)

    OutlinedTextField(
        value = questionTitle,
        onValueChange = onQuestionTitleChange,
        label = { Text("Título") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )

    Spacer(modifier = Modifier.height(8.dp))

    OutlinedTextField(
        value = questionContent,
        onValueChange = onQuestionContentChange,
        label = { Text("Escribe tu pregunta") },
        modifier = Modifier.fillMaxWidth(),
        minLines = 2,
        maxLines = 3,
    )

    Spacer(modifier = Modifier.height(8.dp))

    Button(
        onClick = onPublishQuestion,
        enabled =
            !isCreatingQuestion &&
                questionTitle.trim().length in 5..120 &&
                questionContent.trim().length in 10..2000,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (isCreatingQuestion) "Publicando..." else "Publicar pregunta")
    }

    Spacer(modifier = Modifier.height(16.dp))

    Text("Crear propuesta de votación", style = MaterialTheme.typography.titleMedium)

    OutlinedTextField(
        value = proposalTitle,
        onValueChange = onProposalTitleChange,
        label = { Text("Tema de la propuesta") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )

    OutlinedTextField(
        value = proposalDescription,
        onValueChange = onProposalDescriptionChange,
        label = { Text("Descripción") },
        modifier = Modifier.fillMaxWidth(),
        minLines = 2,
        maxLines = 3,
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = optionFor,
            onValueChange = onOptionForChange,
            label = { Text("Opción 1") },
            modifier = Modifier.weight(1f),
            singleLine = true,
        )

        OutlinedTextField(
            value = optionAgainst,
            onValueChange = onOptionAgainstChange,
            label = { Text("Opción 2") },
            modifier = Modifier.weight(1f),
            singleLine = true,
        )
    }

    Spacer(modifier = Modifier.height(8.dp))

    Button(
        onClick = onPublishProposal,
        enabled =
            !isCreatingProposal &&
                proposalTitle.trim().length in 5..120 &&
                proposalDescription.trim().length in 10..1000 &&
                optionFor.trim().length in 1..80 &&
                optionAgainst.trim().length in 1..80 &&
                !optionFor.trim().equals(optionAgainst.trim(), ignoreCase = true),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (isCreatingProposal) "Publicando propuesta..." else "Publicar propuesta")
    }
}

@Composable
private fun MissionForumProposalCard(
    proposal: MissionForumProposal,
    isVoting: Boolean,
    onVote: (Boolean) -> Unit,
) {
    val totalVotes = proposal.votesFor + proposal.votesAgainst

    val forPercentage =
        if (totalVotes == 0) {
            0
        } else {
            (proposal.votesFor * 100) / totalVotes
        }

    val againstPercentage =
        if (totalVotes == 0) {
            0
        } else {
            (proposal.votesAgainst * 100) / totalVotes
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
        ) {
            Text(
                text = proposal.title,
                style = MaterialTheme.typography.titleMedium,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(text = proposal.description)

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "${proposal.optionFor}: ${proposal.votesFor} votos ($forPercentage%)",
            )

            Text(
                text = "${proposal.optionAgainst}: ${proposal.votesAgainst} votos ($againstPercentage%)",
            )

            Text(
                text = "Total de votos: $totalVotes",
                style = MaterialTheme.typography.bodySmall,
            )

            Spacer(modifier = Modifier.height(8.dp))

            when {
                proposal.myVote != null -> {
                    Text(
                        text =
                            if (proposal.myVote) {
                                "Ya votaste: ${proposal.optionFor}"
                            } else {
                                "Ya votaste: ${proposal.optionAgainst}"
                            },
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onVote(true) },
                            enabled = !isVoting,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(proposal.optionFor)
                        }

                        Button(
                            onClick = { onVote(false) },
                            enabled = !isVoting,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(proposal.optionAgainst)
                        }
                    }

                    if (isVoting) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }
}

@Composable
private fun MissionForumThreadScreen(
    question: MissionForumQuestion,
    onBack: () -> Unit,
    viewModel: MissionForumThreadViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var replyContent by remember { mutableStateOf("") }

    LaunchedEffect(question.id) {
        viewModel.loadReplies(question.id)
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(16.dp),
    ) {
        TextButton(onClick = onBack) {
            Text("Volver al foro")
        }

        Text(
            text = question.title,
            style = MaterialTheme.typography.titleLarge,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(text = question.content)

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Pregunta de: ${
                question.author?.nickname
                    ?: question.author?.fullName
                    ?: "Usuario"
            }",
            style = MaterialTheme.typography.bodySmall,
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Respuestas",
            style = MaterialTheme.typography.titleMedium,
        )

        Spacer(modifier = Modifier.height(8.dp))

        when {
            uiState.isLoading -> {
                CircularProgressIndicator()
            }

            uiState.replies.isEmpty() -> {
                Text("Todavía no hay respuestas. Sé el primero en participar.")
            }

            else -> {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = uiState.replies,
                        key = { it.id },
                    ) { reply ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                            ) {
                                Text(text = reply.content)

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = "Respondió: ${
                                        reply.author?.nickname
                                            ?: reply.author?.fullName
                                            ?: "Usuario"
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                )

                                Text(
                                    text = reply.createdAt,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }

        uiState.error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }

        uiState.successMessage?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }

        OutlinedTextField(
            value = replyContent,
            onValueChange = { replyContent = it },
            label = { Text("Escribe tu respuesta") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 4,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                viewModel.publishReply(question.id, replyContent)
                replyContent = ""
            },
            enabled = !uiState.isSending && replyContent.trim().length in 1..2000,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (uiState.isSending) "Enviando..." else "Publicar respuesta")
        }
    }
}
