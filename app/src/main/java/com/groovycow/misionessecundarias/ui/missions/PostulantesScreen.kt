package com.groovycow.misionessecundarias.ui.missions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.ApplicationDecision
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionApplicant
import com.groovycow.misionessecundarias.ui.missions.live.CancelMissionViewModel
import com.groovycow.misionessecundarias.ui.missions.live.GenerateCodeViewModel
import com.groovycow.misionessecundarias.ui.missions.live.StartMissionViewModel
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelDialog
import com.groovycow.misionessecundarias.ui.theme.PixelGround
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import org.koin.androidx.compose.koinViewModel

/** Gestión de postulantes de una misión propia. */
@Composable
fun PostulantesScreen(
    missionId: String,
    missionTitle: String,
    onBack: () -> Unit,
    missionStatus: String = "",
    maxParticipants: Int = 1,
    onOpenLivePanel: () -> Unit = {},
    onMissionStarted: (Mission) -> Unit = {},
    onMissionCancelled: (Mission) -> Unit = {},
    viewModel: ApplicantsViewModel = koinViewModel(),
    startViewModel: StartMissionViewModel = koinViewModel(),
    cancelViewModel: CancelMissionViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val startState by startViewModel.uiState.collectAsState()
    val cancelState by cancelViewModel.uiState.collectAsState()
    val strikeState by viewModel.strikeState.collectAsState()
    val isCompleted = missionStatus == "Completada"
    var strikeReload by remember(missionId) { mutableIntStateOf(0) }
    var tab by rememberSaveable(missionId) { mutableStateOf(ApplicantTab.initialFor(missionStatus)) }
    var profileUserId by rememberSaveable(missionId) { mutableStateOf<String?>(null) }
    var pendingDecision by remember { mutableStateOf<Pair<MissionApplicant, ApplicationDecision>?>(null) }
    var isCancelDialogOpen by remember { mutableStateOf(false) }

    profileUserId?.let { userId ->
        BackHandler { profileUserId = null }
        Surface(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            PublicProfileScreen(userId = userId, onBack = { profileUserId = null })
        }
        return
    }
    BackHandler(onBack = onBack)

    LaunchedEffect(missionId) { viewModel.loadApplicants(missionId) }
    LaunchedEffect(missionId, isCompleted, strikeReload) {
        if (isCompleted) viewModel.loadStrikeCandidates(missionId)
    }
    LaunchedEffect(startState.startedMission) {
        startState.startedMission?.let { started ->
            startViewModel.consumeStartedMission()
            onMissionStarted(started)
        }
    }
    LaunchedEffect(cancelState.cancelledMission) {
        cancelState.cancelledMission?.let { cancelled ->
            cancelViewModel.consumeCancelledMission()
            onMissionCancelled(cancelled)
        }
    }

    val board =
        remember(uiState.applicants, maxParticipants, missionStatus) {
            ApplicantsBoard(uiState.applicants, maxParticipants, missionStatus)
        }
    val acceptedCount = board.acceptedCount

    Scaffold(containerColor = PixelColors.Night) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ApplicantsHeader(onBack)
            Column(modifier = Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CapacityPanel(missionTitle, board)
                ApplicantTabs(board, tab) { tab = it }
                if (isCompleted && strikeState.missionId == missionId) {
                    if (strikeState.isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = PixelColors.Grass)
                    if (strikeState.hasLoadError) {
                        Text(
                            "No pudimos consultar las llegadas para asignar strikes.",
                            style = PixelBodyStyle,
                            color = PixelColors.MutedText,
                        )
                        PixelTextButton("REINTENTAR CONSULTA", { strikeReload++ }, Modifier.fillMaxWidth())
                    }
                }
                ApplicantsContent(
                    uiState = uiState,
                    board = board,
                    tab = tab,
                    onRetry = { viewModel.loadApplicants(missionId) },
                    onDecide = { applicant, decision -> pendingDecision = applicant to decision },
                    onOpenProfile = { profileUserId = it },
                    acceptedContent = { applicant ->
                        val candidate = strikeState.candidates[applicant.id]
                        if (isCompleted && strikeState.missionId == missionId && candidate != null) {
                            ApplicantStrikeAction(
                                candidate = candidate,
                                participantName = applicant.profile.fullName,
                                state = strikeState,
                                onAssign = { reason -> viewModel.assignStrike(missionId, applicant.id, reason) },
                                onDismissError = viewModel::dismissStrikeError,
                            )
                        }
                    },
                )
            }
            MissionBar(
                missionId = missionId,
                missionStatus = missionStatus,
                isStarting = startState.isStarting,
                isCancelling = cancelState.isCancelling,
                onStart = { startViewModel.start(missionId) },
                onOpenLivePanel = onOpenLivePanel,
                onRequestCancel = { isCancelDialogOpen = true },
            )
            PixelGround()
        }
    }

    pendingDecision?.let { (applicant, decision) ->
        DecisionDialog(
            applicant = applicant,
            decision = decision,
            onDismiss = { pendingDecision = null },
            onConfirm = {
                viewModel.decide(applicant.id, decision)
                pendingDecision = null
            },
        )
    }
    CancelMissionDialogs(
        isDialogOpen = isCancelDialogOpen,
        acceptedCount = acceptedCount,
        error = cancelState.error?.toMessage(),
        onDismissDialog = { isCancelDialogOpen = false },
        onConfirm = {
            isCancelDialogOpen = false
            cancelViewModel.cancel(missionId)
        },
        onDismissError = cancelViewModel::dismissError,
    )
    ResultDialogs(
        startError = startState.error?.toMessage(),
        onDismissStartError = startViewModel::dismissError,
        actionMessage = uiState.actionMessage,
        isActionError = uiState.isActionError,
        onDismissAction = viewModel::dismissNotice,
    )
}

/** Avisos con el resultado de iniciar la misión o decidir sobre una postulación. */
@Composable
private fun ResultDialogs(
    startError: String?,
    onDismissStartError: () -> Unit,
    actionMessage: String?,
    isActionError: Boolean,
    onDismissAction: () -> Unit,
) {
    startError?.let { NoticeDialog("NO SE PUDO INICIAR LA MISIÓN", PixelColors.Redstone, it, onDismissStartError) }
    actionMessage?.let { message ->
        NoticeDialog(
            title = if (isActionError) "NO FUE POSIBLE GUARDAR" else "DECISIÓN GUARDADA",
            color = if (isActionError) PixelColors.Redstone else PixelColors.Grass,
            message = message,
            onDismiss = onDismissAction,
        )
    }
}

@Composable
private fun ApplicantsHeader(onBack: () -> Unit) {
    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = PixelColors.Edge)
        }
        Spacer(Modifier.width(12.dp))
        Text("POSTULANTES", style = PixelTitleStyle, color = PixelColors.Text)
    }
}

@Composable
private fun ApplicantsContent(
    uiState: ApplicantsUiState,
    board: ApplicantsBoard,
    tab: ApplicantTab,
    onRetry: () -> Unit,
    onDecide: (MissionApplicant, ApplicationDecision) -> Unit,
    onOpenProfile: (String) -> Unit,
    acceptedContent: @Composable (MissionApplicant) -> Unit,
) {
    val visible = board.inTab(tab)
    when {
        uiState.isLoading ->
            PixelPanel {
                Text("Buscando postulantes...", style = PixelBodyStyle, color = PixelColors.Text)
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth().height(12.dp), color = PixelColors.Grass, trackColor = PixelColors.Slot)
            }
        uiState.error != null ->
            PixelPanel {
                Text(uiState.error, style = PixelBodyStyle, color = PixelColors.Text)
                Spacer(Modifier.height(10.dp))
                PixelTextButton("REINTENTAR", onRetry, Modifier.fillMaxWidth(), PixelColors.Redstone, PixelColors.OnRedstone)
            }
        visible.isEmpty() -> PixelPanel { Text(emptyText(tab, board), style = PixelBodyStyle, color = PixelColors.Text) }
        else ->
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visible, key = { it.id }) { applicant ->
                    ApplicantCard(
                        applicant = applicant,
                        board = board,
                        isUpdating = uiState.updatingApplicationId == applicant.id,
                        onAccept = { onDecide(applicant, ApplicationDecision.ACCEPT) },
                        onReject = { onDecide(applicant, ApplicationDecision.REJECT) },
                        onOpenProfile = { onOpenProfile(applicant.solverId) },
                        extraContent = { if (tab == ApplicantTab.TEAM) acceptedContent(applicant) },
                        frame = uiState.progress[applicant.solverId]?.equippedFrame,
                    )
                }
            }
    }
}

private fun emptyText(
    tab: ApplicantTab,
    board: ApplicantsBoard,
): String =
    when {
        board.applicants.isEmpty() -> "Todavía no hay postulantes. ¡Pronto podría llegar un nuevo compañero de aventura!"
        tab == ApplicantTab.PENDING -> "No hay postulaciones nuevas."
        tab == ApplicantTab.TEAM -> "Todavía no has aceptado a nadie."
        else -> "No has rechazado postulaciones."
    }

/** Acción de la misión, fija al pie. */
@Composable
private fun MissionBar(
    missionId: String,
    missionStatus: String,
    isStarting: Boolean,
    isCancelling: Boolean,
    onStart: () -> Unit,
    onOpenLivePanel: () -> Unit,
    onRequestCancel: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (missionStatus) {
            "Cancelada" -> Text("MISIÓN CANCELADA", style = PixelTitleStyle, color = PixelColors.Redstone)
            "Completada" -> {
                Text("✓ MISIÓN COMPLETADA", style = PixelTitleStyle, color = PixelColors.Grass)
                CompletedMissionCode(missionId)
            }
            "En progreso" ->
                PixelTextButton("VER PANEL EN VIVO", onOpenLivePanel, Modifier.fillMaxWidth(), PixelColors.Diamond, PixelColors.OnDiamond)
            else ->
                if (isStarting) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = PixelColors.Gold)
                } else {
                    PixelTextButton("INICIAR MISIÓN", onStart, Modifier.fillMaxWidth(), PixelColors.Gold, PixelColors.OnGold)
                }
        }
        if (missionStatus in CANCELLABLE_MISSION_STATUSES) {
            if (isCancelling) {
                CircularProgressIndicator(Modifier.size(28.dp), color = PixelColors.Redstone)
            } else {
                PixelTextButton(
                    "CANCELAR MISIÓN",
                    onRequestCancel,
                    Modifier.fillMaxWidth(),
                    PixelColors.Redstone,
                    PixelColors.OnRedstone,
                )
            }
        }
    }
}

/** Estados desde los que el publicador puede cancelar su misión (HU-038). */
internal val CANCELLABLE_MISSION_STATUSES = setOf("Publicada", "Asignada")

/** Mensaje de confirmación de cancelación según cuántos participantes ya fueron aceptados. */
internal fun cancelMissionWarning(acceptedCount: Int): String =
    if (acceptedCount <= 0) {
        "¿Confirmas que deseas cancelar esta misión? Dejará de mostrarse en la búsqueda y ya no podrá realizarse."
    } else {
        val participants =
            if (acceptedCount == 1) "1 participante aceptado" else "$acceptedCount participantes aceptados"
        "Esta misión tiene $participants. Al cancelarla, la actividad queda liberada y los postulantes " +
            "verán el estado \"Cancelada\". ¿Deseas continuar?"
    }

@Composable
private fun CancelMissionDialogs(
    isDialogOpen: Boolean,
    acceptedCount: Int,
    error: String?,
    onDismissDialog: () -> Unit,
    onConfirm: () -> Unit,
    onDismissError: () -> Unit,
) {
    if (isDialogOpen) {
        CancelMissionDialog(acceptedCount, onDismissDialog, onConfirm)
    }
    error?.let { NoticeDialog("NO SE PUDO CANCELAR LA MISIÓN", PixelColors.Redstone, it, onDismissError) }
}

@Composable
private fun CancelMissionDialog(
    acceptedCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    PixelDialog(
        title = "CANCELAR MISIÓN",
        titleColor = PixelColors.Redstone,
        message = cancelMissionWarning(acceptedCount),
        onDismiss = onDismiss,
    ) {
        PixelTextButton("SÍ, CANCELAR", onConfirm, Modifier.fillMaxWidth(), PixelColors.Redstone, PixelColors.OnRedstone)
        PixelTextButton("VOLVER", onDismiss, Modifier.fillMaxWidth())
    }
}

@Composable
private fun DecisionDialog(
    applicant: MissionApplicant,
    decision: ApplicationDecision,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val accepting = decision == ApplicationDecision.ACCEPT
    val color = if (accepting) PixelColors.Grass else PixelColors.Redstone
    PixelDialog(
        title = if (accepting) "ACEPTAR POSTULACIÓN" else "RECHAZAR POSTULACIÓN",
        titleColor = color,
        message = "¿Confirmas que deseas ${if (accepting) "aceptar" else "rechazar"} a ${applicant.profile.fullName}?",
        onDismiss = onDismiss,
    ) {
        PixelTextButton("CONFIRMAR", onConfirm, Modifier.fillMaxWidth(), color, PixelColors.Edge)
        PixelTextButton("VOLVER", onDismiss, Modifier.fillMaxWidth())
    }
}

@Composable
private fun NoticeDialog(
    title: String,
    color: Color,
    message: String,
    onDismiss: () -> Unit,
) {
    PixelDialog(title = title, titleColor = color, message = message, onDismiss = onDismiss) {
        PixelTextButton("ACEPTAR", onDismiss, Modifier.fillMaxWidth(), color, PixelColors.Edge)
    }
}

@Composable
private fun CompletedMissionCode(
    missionId: String,
    viewModel: GenerateCodeViewModel = koinViewModel(key = "completed-code:$missionId"),
) {
    val state by viewModel.uiState.collectAsState()
    var isOpen by remember(missionId) { mutableStateOf(false) }

    PixelTextButton(
        text = "MOSTRAR CÓDIGO DE CIERRE",
        onClick = {
            isOpen = true
            viewModel.generateCode(missionId)
        },
        modifier = Modifier.fillMaxWidth(),
    )

    if (isOpen) {
        val code = state.verificationCode
        val message =
            when {
                code != null -> "Código de cierre de la misión:"
                state.isGenerating -> "Consultando el código..."
                else -> state.error?.toMessage() ?: "No se pudo recuperar el código."
            }
        PixelDialog(title = "CÓDIGO DE VERIFICACIÓN", titleColor = PixelColors.Gold, message = message, onDismiss = { isOpen = false }) {
            if (code != null) SelectionContainer { Text(code, style = PixelTitleStyle, color = PixelColors.Gold) }
            PixelTextButton("CERRAR", { isOpen = false }, Modifier.fillMaxWidth())
        }
    }
}
