package com.groovycow.misionessecundarias.ui.missions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.domain.model.CreateForumProposal
import com.groovycow.misionessecundarias.domain.model.MissionForumProposal
import com.groovycow.misionessecundarias.domain.model.MissionForumQuestion
import org.koin.androidx.compose.koinViewModel

// Paleta de Colores Pixel Art
private val PixelBg = Color(0xFF12172A)
private val PixelCardBg = Color(0xFF1E2542)
private val PixelBorder = Color(0xFF0B0D18)
private val PixelGreen = Color(0xFF6FD45A)
private val PixelGold = Color(0xFFF2B632)
private val PixelBlue = Color(0xFF5BB3F0)
private val PixelPurple = Color(0xFFB79CF5)
private val PixelCoral = Color(0xFFE85D3F)
private val PixelDisabledBg = Color(0xFF323B5C)
private val PixelMutedText = Color(0xFFA0AABF)
private val PixelGrass = Color(0xFF5FB544)
private val PixelDirt = Color(0xFF6B4A2F)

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

    Scaffold(containerColor = PixelBg) { paddingValues ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                MissionForumHeader(
                    missionTitle = missionTitle,
                    onBack = onBack,
                )
            }

            item {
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
            }

            uiState.error?.let { errorText ->
                item {
                    Text(
                        text = errorText,
                        color = PixelCoral,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            proposalState.error?.let { errorText ->
                item {
                    Text(
                        text = errorText,
                        color = PixelCoral,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            proposalState.successMessage?.let { successText ->
                item {
                    Text(
                        text = successText,
                        color = PixelGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            when {
                uiState.isLoading || proposalState.isLoading -> {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = PixelGold)
                        }
                    }
                }

                else -> {
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "PROPUESTAS DE VOTACIÓN",
                            color = PixelGold,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    if (proposalState.proposals.isEmpty()) {
                        item {
                            PixelArtCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Todavía no hay propuestas de votación.",
                                    color = PixelMutedText,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    } else {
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
                    }

                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "PREGUNTAS DEL FORO",
                            color = PixelGold,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    if (uiState.questions.isEmpty()) {
                        item {
                            PixelArtCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Todavía no hay preguntas en este foro.",
                                    color = PixelMutedText,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    } else {
                        items(
                            items = uiState.questions,
                            key = { "question_${it.id}" },
                        ) { question ->
                            QuestionCardItem(
                                question = question,
                                onClick = { selectedQuestion = question },
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                PixelGroundFooter()
            }
        }
    }
}

@Composable
private fun MissionForumHeader(
    missionTitle: String,
    onBack: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelArtButton(
                onClick = onBack,
                backgroundColor = PixelBlue,
                paddingHorizontal = 12.dp,
                paddingVertical = 6.dp,
                shadowOffset = 4.dp,
            ) {
                Text(
                    text = "VOLVER",
                    color = PixelBorder,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            Text(
                text = "FORO DE LA MISIÓN",
                color = PixelGold,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }

        PixelArtCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                Text(
                    text = "MISIÓN ACTUAL",
                    color = PixelBlue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = missionTitle,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun QuestionCardItem(
    question: MissionForumQuestion,
    onClick: () -> Unit,
) {
    PixelArtCard(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
    ) {
        Column {
            Text(
                text = question.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = question.content,
                color = PixelMutedText,
                fontSize = 13.sp,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Publicado por: ${
                        question.author?.nickname
                            ?: question.author?.fullName
                            ?: "Usuario"
                    }",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )

                Text(
                    text = "VER DEBATE >",
                    color = PixelGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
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
    val textFieldColors =
        OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PixelGold,
            unfocusedBorderColor = PixelBorder,
            focusedContainerColor = PixelBg,
            unfocusedContainerColor = PixelBg,
            focusedLabelColor = PixelGold,
            unfocusedLabelColor = PixelMutedText,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
        )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Formulario Publicar Pregunta
        PixelArtCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                Text(
                    text = "PUBLICAR PREGUNTA",
                    color = PixelGold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = questionTitle,
                    onValueChange = onQuestionTitleChange,
                    label = { Text("Título de la duda") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = textFieldColors,
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = questionContent,
                    onValueChange = onQuestionContentChange,
                    label = { Text("Detalla tu consulta") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 3,
                    colors = textFieldColors,
                )

                Spacer(modifier = Modifier.height(12.dp))

                val isQuestionValid =
                    !isCreatingQuestion &&
                        questionTitle.trim().length in 5..120 &&
                        questionContent.trim().length in 10..2000

                PixelArtButton(
                    onClick = onPublishQuestion,
                    enabled = isQuestionValid,
                    backgroundColor = PixelGreen,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isCreatingQuestion) "PUBLICANDO..." else "PUBLICAR PREGUNTA",
                        color = PixelBorder,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }

        // Formulario Crear Propuesta
        PixelArtCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                Text(
                    text = "CREAR PROPUESTA DE VOTACIÓN",
                    color = PixelPurple,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = proposalTitle,
                    onValueChange = onProposalTitleChange,
                    label = { Text("Tema de la propuesta") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = textFieldColors,
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = proposalDescription,
                    onValueChange = onProposalDescriptionChange,
                    label = { Text("Descripción") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 3,
                    colors = textFieldColors,
                )

                Spacer(modifier = Modifier.height(8.dp))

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
                        colors = textFieldColors,
                    )

                    OutlinedTextField(
                        value = optionAgainst,
                        onValueChange = onOptionAgainstChange,
                        label = { Text("Opción 2") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        colors = textFieldColors,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                val isProposalValid =
                    !isCreatingProposal &&
                        proposalTitle.trim().length in 5..120 &&
                        proposalDescription.trim().length in 10..1000 &&
                        optionFor.trim().length in 1..80 &&
                        optionAgainst.trim().length in 1..80 &&
                        !optionFor.trim().equals(optionAgainst.trim(), ignoreCase = true)

                PixelArtButton(
                    onClick = onPublishProposal,
                    enabled = isProposalValid,
                    backgroundColor = PixelPurple,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isCreatingProposal) "PUBLICANDO..." else "PUBLICAR PROPUESTA",
                        color = PixelBorder,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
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

    PixelArtCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            Text(
                text = proposal.title,
                color = PixelGold,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = proposal.description,
                color = Color.White,
                fontSize = 13.sp,
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Barra de progreso Pixel Art para votación
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .background(PixelBg)
                        .border(2.dp, PixelBorder)
                        .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val filledBlocks = if (totalVotes == 0) 5 else (forPercentage / 10).coerceIn(0, 10)
                for (block in 1..10) {
                    val isFor = block <= filledBlocks
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(if (isFor) PixelGreen else PixelCoral)
                                .border(1.dp, PixelBorder),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${proposal.optionFor}: ${proposal.votesFor} ($forPercentage%)",
                    color = PixelGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${proposal.optionAgainst}: ${proposal.votesAgainst} ($againstPercentage%)",
                    color = PixelCoral,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = "Total de votos: $totalVotes",
                color = PixelMutedText,
                fontSize = 11.sp,
            )

            Spacer(modifier = Modifier.height(10.dp))

            when {
                proposal.myVote != null -> {
                    PixelArtCard(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = PixelBg,
                        shadowOffset = 2.dp,
                    ) {
                        Text(
                            text =
                                if (proposal.myVote) {
                                    "✓ Tu voto registrado: ${proposal.optionFor}"
                                } else {
                                    "✓ Tu voto registrado: ${proposal.optionAgainst}"
                                },
                            color = PixelGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PixelArtButton(
                            onClick = { onVote(true) },
                            enabled = !isVoting,
                            backgroundColor = PixelGreen,
                            modifier = Modifier.weight(1f),
                            shadowOffset = 4.dp,
                            paddingVertical = 8.dp,
                        ) {
                            Text(
                                text = proposal.optionFor.uppercase(),
                                color = PixelBorder,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }

                        PixelArtButton(
                            onClick = { onVote(false) },
                            enabled = !isVoting,
                            backgroundColor = PixelCoral,
                            modifier = Modifier.weight(1f),
                            shadowOffset = 4.dp,
                            paddingVertical = 8.dp,
                        ) {
                            Text(
                                text = proposal.optionAgainst.uppercase(),
                                color = PixelBorder,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }

                    if (isVoting) {
                        Spacer(modifier = Modifier.height(6.dp))
                        CircularProgressIndicator(
                            color = PixelGold,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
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

    val textFieldColors =
        OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PixelGold,
            unfocusedBorderColor = PixelBorder,
            focusedContainerColor = PixelBg,
            unfocusedContainerColor = PixelBg,
            focusedLabelColor = PixelGold,
            unfocusedLabelColor = PixelMutedText,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
        )

    LaunchedEffect(question.id) {
        viewModel.loadReplies(question.id)
    }

    Scaffold(containerColor = PixelBg) { paddingValues ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PixelArtButton(
                        onClick = onBack,
                        backgroundColor = PixelBlue,
                        paddingHorizontal = 12.dp,
                        paddingVertical = 6.dp,
                        shadowOffset = 4.dp,
                    ) {
                        Text(
                            text = "VOLVER AL FORO",
                            color = PixelBorder,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    Text(
                        text = "DEBATE",
                        color = PixelGold,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            item {
                PixelArtCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            text = question.title,
                            color = PixelGold,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = question.content,
                            color = Color.White,
                            fontSize = 14.sp,
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Pregunta de: ${
                                question.author?.nickname
                                    ?: question.author?.fullName
                                    ?: "Usuario"
                            }",
                            color = PixelMutedText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "RESPUESTAS Y DEBATE",
                    color = PixelGold,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            when {
                uiState.isLoading -> {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = PixelGold)
                        }
                    }
                }

                uiState.replies.isEmpty() -> {
                    item {
                        PixelArtCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Todavía no hay respuestas. Sé el primero en participar.",
                                color = PixelMutedText,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }

                else -> {
                    items(
                        items = uiState.replies,
                        key = { it.id },
                    ) { reply ->
                        PixelArtCard(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Text(
                                    text = reply.content,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Respondió: ${
                                            reply.author?.nickname
                                                ?: reply.author?.fullName
                                                ?: "Usuario"
                                        }",
                                        color = PixelBlue,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )

                                    Text(
                                        text = reply.createdAt,
                                        color = PixelMutedText,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            uiState.error?.let { errorText ->
                item {
                    Text(
                        text = errorText,
                        color = PixelCoral,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            uiState.successMessage?.let { successText ->
                item {
                    Text(
                        text = successText,
                        color = PixelGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            item {
                PixelArtCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            text = "RESPONDER EN ESTE HILO",
                            color = PixelGold,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = replyContent,
                            onValueChange = { replyContent = it },
                            label = { Text("Escribe tu respuesta") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 4,
                            colors = textFieldColors,
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        val isReplyValid = !uiState.isSending && replyContent.trim().length in 1..2000

                        PixelArtButton(
                            onClick = {
                                viewModel.publishReply(question.id, replyContent)
                                replyContent = ""
                            },
                            enabled = isReplyValid,
                            backgroundColor = PixelGreen,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (uiState.isSending) "ENVIANDO..." else "PUBLICAR RESPUESTA",
                                color = PixelBorder,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                PixelGroundFooter()
            }
        }
    }
}

@Composable
private fun PixelArtCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = PixelCardBg,
    borderColor: Color = PixelBorder,
    borderWidth: Dp = 4.dp,
    shadowOffset: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .offset(x = shadowOffset, y = shadowOffset)
                    .background(borderColor),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(backgroundColor)
                    .border(borderWidth, borderColor)
                    .padding(14.dp),
            content = content,
        )
    }
}

@Composable
private fun PixelArtButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backgroundColor: Color = PixelCardBg,
    borderColor: Color = PixelBorder,
    borderWidth: Dp = 4.dp,
    shadowOffset: Dp = 6.dp,
    paddingHorizontal: Dp = 14.dp,
    paddingVertical: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val bg = if (enabled) backgroundColor else PixelDisabledBg
    val border = if (enabled) borderColor else PixelBorder

    Box(
        modifier =
            if (enabled) {
                modifier.clickable(onClick = onClick)
            } else {
                modifier
            },
    ) {
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .offset(x = shadowOffset, y = shadowOffset)
                    .background(border),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(bg)
                    .border(borderWidth, border)
                    .padding(horizontal = paddingHorizontal, vertical = paddingVertical),
            content = content,
        )
    }
}

@Composable
private fun PixelGroundFooter(modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .height(24.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(PixelGrass),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .background(PixelDirt),
        )
    }
}
