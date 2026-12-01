
package com.groovycow.misionessecundarias.ui.missions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.groovycow.misionessecundarias.domain.model.ApplicationDecision
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionApplicant
import com.groovycow.misionessecundarias.ui.missions.live.GenerateCodeViewModel
import com.groovycow.misionessecundarias.ui.missions.live.StartMissionViewModel
import org.koin.androidx.compose.koinViewModel
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostulantesScreen(
    missionId: String,
    missionTitle: String,
    onBack: () -> Unit,
    missionStatus: String = "",
    onOpenLivePanel: () -> Unit = {},
    onMissionStarted: (Mission) -> Unit = {},
    onOpenPublicProfile: (String) -> Unit = {},
    viewModel: ApplicantsViewModel = koinViewModel(),
    startViewModel: StartMissionViewModel = koinViewModel(),
) {
    val isMissionInProgress = missionStatus == "En progreso"
    val isMissionCompleted = missionStatus == "Completada"
    val isMissionCancelled = missionStatus == "Cancelada"
    val uiState by viewModel.uiState.collectAsState()
    val startState by startViewModel.uiState.collectAsState()
    val strikeState by viewModel.strikeState.collectAsState()
    var strikeReload by remember(missionId) { mutableIntStateOf(0) }

    LaunchedEffect(missionId, isMissionCompleted, strikeReload) {
        if (isMissionCompleted) viewModel.loadStrikeCandidates(missionId)
    }

    var pendingDecision by remember {
        mutableStateOf<Pair<MissionApplicant, ApplicationDecision>?>(null)
    }

    LaunchedEffect(missionId) {
        viewModel.loadApplicants(missionId)
    }

    LaunchedEffect(startState.startedMission) {
        startState.startedMission?.let { started ->
            startViewModel.consumeStartedMission()
            onMissionStarted(started)
        }
    }

    Scaffold(
        containerColor = ApplicantsSand,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Postulantes",
                        color = ApplicantsForest,
                        fontWeight = FontWeight.ExtraBold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = ApplicantsOrange,
                        )
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = ApplicantsSand,
                    ),
            )
        },
    ) { paddingValues ->
        ApplicantsScreenContent(
            missionTitle = missionTitle,
            modifier = Modifier.padding(paddingValues),
            isMissionInProgress = isMissionInProgress,
            isMissionCompleted = isMissionCompleted,
            isMissionCancelled = isMissionCancelled,
            isStarting = startState.isStarting,
            onStart = { startViewModel.start(missionId) },
            onOpenLivePanel = onOpenLivePanel,
            completedMissionContent = {
                CompletedMissionCode(missionId)
                if (strikeState.missionId == missionId) {
                    if (strikeState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    }
                    if (strikeState.hasLoadError) {
                        Text("No pudimos consultar las llegadas para asignar strikes.")
                        TextButton(onClick = { strikeReload++ }) { Text("Reintentar consulta") }
                    }
                }
            },
            acceptedApplicantContent = { applicant ->
                if (isMissionCompleted && strikeState.missionId == missionId) {
                    strikeState.candidates[applicant.id]?.let { candidate ->
                        ApplicantStrikeAction(
                            candidate = candidate,
                            participantName = applicant.profile.fullName,
                            state = strikeState,
                            onAssign = { reason -> viewModel.assignStrike(missionId, applicant.id, reason) },
                            onDismissError = viewModel::dismissStrikeError,
                        )
                    }
                }
            },
            isLoading = uiState.isLoading,
            error = uiState.error,
            applicants = uiState.applicants,
            updatingApplicationId = uiState.updatingApplicationId,
            onAccept = { applicant ->
                pendingDecision = applicant to ApplicationDecision.ACCEPT
            },
            onReject = { applicant ->
                pendingDecision = applicant to ApplicationDecision.REJECT
            },
            onOpenPublicProfile = onOpenPublicProfile,
        )
    }

    DecisionConfirmationDialog(
        pendingDecision = pendingDecision,
        onDismiss = { pendingDecision = null },
        onConfirm = { applicant, decision ->
            viewModel.decide(applicant.id, decision)
            pendingDecision = null
        },
    )

    startState.error?.let { error ->
        StartErrorDialog(
            message = error.toMessage(),
            onDismiss = startViewModel::dismissError,
        )
    }

    ActionMessageDialog(
        message = uiState.actionMessage,
        isError = uiState.isActionError,
        onDismiss = viewModel::dismissNotice,
    )
}

@Composable
private fun ApplicantsScreenContent(
    missionTitle: String,
    modifier: Modifier = Modifier,
    isMissionInProgress: Boolean,
    isMissionCompleted: Boolean,
    isMissionCancelled: Boolean,
    isStarting: Boolean,
    onStart: () -> Unit,
    onOpenLivePanel: () -> Unit,
    completedMissionContent: @Composable () -> Unit,
    isLoading: Boolean,
    error: String?,
    applicants: List<MissionApplicant>,
    updatingApplicationId: String?,
    onAccept: (MissionApplicant) -> Unit,
    onReject: (MissionApplicant) -> Unit,
    onOpenPublicProfile: (String) -> Unit,
    acceptedApplicantContent: @Composable (MissionApplicant) -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
    ) {
        Text(
            text = missionTitle,
            modifier = Modifier.fillMaxWidth(),
            color = ApplicantsForest,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(12.dp))

        ApplicantsGuide(
            message = "Revisa a quienes quieren unirse y decide quién participará en tu misión.",
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (isMissionCancelled) {
            Text(
                text = "Misión cancelada",
                modifier = Modifier.fillMaxWidth(),
                color = ApplicantsForest,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
        } else {
            LiveActionButton(
                isMissionInProgress = isMissionInProgress,
                isMissionCompleted = isMissionCompleted,
                isStarting = isStarting,
                onStart = onStart,
                onOpenLivePanel = onOpenLivePanel,
            )
        }

        if (isMissionCompleted) completedMissionContent()

        Spacer(modifier = Modifier.height(14.dp))

        ApplicantsListContent(
            isLoading = isLoading,
            error = error,
            applicants = applicants,
            updatingApplicationId = updatingApplicationId,
            onAccept = onAccept,
            onReject = onReject,
            onOpenPublicProfile = onOpenPublicProfile,
            acceptedApplicantContent = acceptedApplicantContent,
        )
    }
}

@Composable
private fun ApplicantsListContent(
    isLoading: Boolean,
    error: String?,
    applicants: List<MissionApplicant>,
    updatingApplicationId: String?,
    onAccept: (MissionApplicant) -> Unit,
    onReject: (MissionApplicant) -> Unit,
    onOpenPublicProfile: (String) -> Unit,
    acceptedApplicantContent: @Composable (MissionApplicant) -> Unit,
) {
    when {
        isLoading -> {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = ApplicantsTeal,
                )
            }
        }

        error != null -> {
            ApplicantsMessage(
                message = error,
                accentColor = ApplicantsCoral,
            )
        }

        applicants.isEmpty() -> {
            ApplicantsMessage(
                message = "Todavía no hay postulantes. ¡Pronto podría llegar un nuevo compañero de aventura!",
                accentColor = ApplicantsOrange,
            )
        }

        else -> {
            ApplicantsLazyList(
                applicants = applicants,
                updatingApplicationId = updatingApplicationId,
                onAccept = onAccept,
                onReject = onReject,
                onOpenPublicProfile = onOpenPublicProfile,
                acceptedApplicantContent = acceptedApplicantContent,
            )
        }
    }
}

@Composable
private fun ApplicantsLazyList(
    applicants: List<MissionApplicant>,
    updatingApplicationId: String?,
    onAccept: (MissionApplicant) -> Unit,
    onReject: (MissionApplicant) -> Unit,
    onOpenPublicProfile: (String) -> Unit,
    acceptedApplicantContent: @Composable (MissionApplicant) -> Unit,
) {
    val acceptedApplicants =
        applicants.filter {
            it.status == "Aceptado"
        }

    val otherApplicants =
        applicants.filter {
            it.status != "Aceptado"
        }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (acceptedApplicants.isNotEmpty()) {
            item {
                Text(
                    text = "Participantes aceptados (${acceptedApplicants.size})",
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    color = ApplicantsForest,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            items(
                items = acceptedApplicants,
                key = { "accepted_${it.id}" },
            ) { applicant ->
                ApplicantCard(
                    applicant = applicant,
                    isUpdating = false,
                    onAccept = {},
                    onReject = {},
                    strikeContent = { acceptedApplicantContent(applicant) },
                    onOpenProfile = {
                        onOpenPublicProfile(applicant.solverId)
                    },
                )
            }
        }

        if (otherApplicants.isNotEmpty()) {
            item {
                Text(
                    text = "Postulaciones",
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    color = ApplicantsForest,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            items(
                items = otherApplicants,
                key = { it.id },
            ) { applicant ->
                ApplicantCard(
                    applicant = applicant,
                    isUpdating = updatingApplicationId == applicant.id,
                    onAccept = { onAccept(applicant) },
                    onReject = { onReject(applicant) },
                    onOpenProfile = {
                        onOpenPublicProfile(applicant.solverId)
                    },
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DecisionConfirmationDialog(
    pendingDecision: Pair<MissionApplicant, ApplicationDecision>?,
    onDismiss: () -> Unit,
    onConfirm: (MissionApplicant, ApplicationDecision) -> Unit,
) {
    pendingDecision?.let { (applicant, decision) ->
        val verb =
            if (decision == ApplicationDecision.ACCEPT) {
                "aceptar"
            } else {
                "rechazar"
            }

        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = ApplicantsCream,
            title = {
                Text(
                    text =
                        if (decision == ApplicationDecision.ACCEPT) {
                            "Aceptar postulación"
                        } else {
                            "Rechazar postulación"
                        },
                    color = ApplicantsForest,
                    fontWeight = FontWeight.ExtraBold,
                )
            },
            text = {
                Text(
                    text = "¿Confirmas que deseas $verb a ${applicant.profile.fullName}?",
                    color = ApplicantsBrown,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onConfirm(applicant, decision)
                    },
                ) {
                    Text(
                        "Confirmar",
                        color = ApplicantsOrange,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Volver", color = ApplicantsForest)
                }
            },
        )
    }
}

@Composable
private fun ActionMessageDialog(
    message: String?,
    isError: Boolean,
    onDismiss: () -> Unit,
) {
    if (message != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = ApplicantsCream,
            title = {
                Text(
                    text =
                        if (isError) {
                            "No fue posible guardar"
                        } else {
                            "Decisión guardada"
                        },
                    color =
                        if (isError) {
                            ApplicantsCoral
                        } else {
                            ApplicantsForest
                        },
                    fontWeight = FontWeight.ExtraBold,
                )
            },
            text = {
                Text(message, color = ApplicantsBrown)
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text(
                        "Aceptar",
                        color = ApplicantsForest,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
        )
    }
}

@Composable
private fun CompletedMissionCode(
    missionId: String,
    viewModel: GenerateCodeViewModel = koinViewModel(key = "completed-code:$missionId"),
) {
    val state by viewModel.uiState.collectAsState()
    var isOpen by remember(missionId) { mutableStateOf(false) }

    OutlinedButton(
        onClick = {
            isOpen = true
            viewModel.generateCode(missionId)
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Mostrar código de cierre")
    }

    if (isOpen) {
        AlertDialog(
            onDismissRequest = { isOpen = false },
            title = { Text("Código de verificación") },
            text = {
                val code = state.verificationCode
                when {
                    code != null -> SelectionContainer { Text(code) }
                    state.isGenerating -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    else -> Text(state.error?.toMessage() ?: "No se pudo recuperar el código.")
                }
            },
            confirmButton = {
                TextButton(onClick = { isOpen = false }) { Text("Cerrar") }
            },
        )
    }
}

@Composable
private fun LiveActionButton(
    isMissionInProgress: Boolean,
    isMissionCompleted: Boolean,
    isStarting: Boolean,
    onStart: () -> Unit,
    onOpenLivePanel: () -> Unit,
) {
    if (isMissionCompleted) {
        Text(
            text = "Misión completada",
            modifier = Modifier.fillMaxWidth(),
            color = ApplicantsLeaf,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
        )
    } else if (isMissionInProgress) {
        OutlinedButton(
            onClick = onOpenLivePanel,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(2.dp, ApplicantsTeal),
            colors =
                ButtonDefaults.outlinedButtonColors(
                    contentColor = ApplicantsTeal,
                ),
        ) {
            Text("Ver panel en vivo", fontWeight = FontWeight.ExtraBold)
        }
    } else {
        Button(
            onClick = onStart,
            enabled = !isStarting,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = ApplicantsOrange,
                    contentColor = ApplicantsCream,
                ),
        ) {
            if (isStarting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = ApplicantsCream,
                    strokeWidth = 2.dp,
                )
            } else {
                Text("Iniciar Misión", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun StartErrorDialog(
    message: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ApplicantsCream,
        title = {
            Text(
                text = "No se pudo iniciar la misión",
                color = ApplicantsCoral,
                fontWeight = FontWeight.ExtraBold,
            )
        },
        text = {
            Text(message, color = ApplicantsBrown)
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    "Aceptar",
                    color = ApplicantsForest,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
    )
}

@Composable
private fun ApplicantCard(
    applicant: MissionApplicant,
    isUpdating: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onOpenProfile: () -> Unit,
    strikeContent: @Composable () -> Unit = {},
) {
    val accent =
        when (applicant.status) {
            "Aceptado" -> ApplicantsLeaf
            "Rechazado" -> ApplicantsCoral
            else -> ApplicantsOrange
        }

    val formattedDate =
        runCatching {
            OffsetDateTime.parse(applicant.appliedAt).format(
                DateTimeFormatter.ofPattern(
                    "d 'de' MMMM 'a las' HH:mm",
                    Locale("es", "CO"),
                ),
            )
        }.getOrDefault(applicant.appliedAt)

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenProfile),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(3.dp, accent),
        colors =
            CardDefaults.cardColors(
                containerColor = ApplicantsCream,
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            ApplicantCardHeader(
                applicant = applicant,
                accent = accent,
                formattedDate = formattedDate,
            )

            Text(
                text = "Ver perfil público",
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                color = ApplicantsTeal,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
            )

            strikeContent()

            if (applicant.status == "Postulado") {
                ApplicantDecisionButtons(
                    isUpdating = isUpdating,
                    onAccept = onAccept,
                    onReject = onReject,
                )
            }
        }
    }
}

@Composable
private fun ApplicantCardHeader(
    applicant: MissionApplicant,
    accent: Color,
    formattedDate: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ApplicantAvatar(applicant = applicant)

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text =
                    applicant.profile.nickname
                        ?.takeIf { it.isNotBlank() }
                        ?: applicant.profile.fullName,
                color = ApplicantsForest,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
            )

            if (
                !applicant.profile.nickname.isNullOrBlank() &&
                applicant.profile.nickname != applicant.profile.fullName
            ) {
                Text(
                    text = applicant.profile.fullName,
                    color = ApplicantsBrown,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Text(
                text = "Se postuló el $formattedDate",
                color = ApplicantsBrown,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Text(
            text = applicant.status,
            color = accent,
            fontWeight = FontWeight.ExtraBold,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun ApplicantAvatar(applicant: MissionApplicant) {
    if (!applicant.profile.avatarUrl.isNullOrBlank()) {
        AsyncImage(
            model = applicant.profile.avatarUrl,
            contentDescription = "Foto de perfil de ${applicant.profile.nickname ?: applicant.profile.fullName}",
            modifier =
                Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(ApplicantsLightLeaf),
        )
    } else {
        Icon(
            imageVector = Icons.Default.Person,
            contentDescription = "Foto de perfil no disponible",
            tint = ApplicantsForest,
            modifier =
                Modifier
                    .size(46.dp)
                    .background(ApplicantsLightLeaf, CircleShape)
                    .padding(8.dp),
        )
    }
}

@Composable
private fun ApplicantDecisionButtons(
    isUpdating: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
) {
    Spacer(modifier = Modifier.height(14.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(
            onClick = onAccept,
            enabled = !isUpdating,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = ApplicantsLeaf,
                    contentColor = ApplicantsCream,
                ),
        ) {
            if (isUpdating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = ApplicantsCream,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    "Aceptar",
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }

        OutlinedButton(
            onClick = onReject,
            enabled = !isUpdating,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(2.dp, ApplicantsCoral),
            colors =
                ButtonDefaults.outlinedButtonColors(
                    contentColor = ApplicantsCoral,
                ),
        ) {
            Text(
                "Rechazar",
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun ApplicantsGuide(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(3.dp, ApplicantsTeal),
        colors =
            CardDefaults.cardColors(
                containerColor = ApplicantsLightRiver,
            ),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(16.dp),
            color = ApplicantsBrown,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ApplicantsMessage(
    message: String,
    accentColor: Color,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(3.dp, accentColor),
        colors =
            CardDefaults.cardColors(
                containerColor = ApplicantsCream,
            ),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(20.dp),
            color = ApplicantsBrown,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private val ApplicantsForest = Color(0xFF214E34)
private val ApplicantsLeaf = Color(0xFF64A95C)
private val ApplicantsLightLeaf = Color(0xFFDCEFD3)
private val ApplicantsTeal = Color(0xFF38A89D)
private val ApplicantsLightRiver = Color(0xFFCDEDEA)
private val ApplicantsOrange = Color(0xFFE58A3A)
private val ApplicantsSand = Color(0xFFF7F3E8)
private val ApplicantsCream = Color(0xFFFFFCF3)
private val ApplicantsBrown = Color(0xFF594A3C)
private val ApplicantsCoral = Color(0xFFE85D3F)
