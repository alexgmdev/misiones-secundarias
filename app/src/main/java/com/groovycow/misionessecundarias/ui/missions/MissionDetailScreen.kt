package com.groovycow.misionessecundarias.ui.missions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.groovycow.misionessecundarias.domain.model.CapacityPolicy
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.model.PublisherReputation
import com.groovycow.misionessecundarias.domain.model.ReportTarget
import com.groovycow.misionessecundarias.ui.applications.ApplicationUiState
import com.groovycow.misionessecundarias.ui.applications.ApplicationViewModel
import com.groovycow.misionessecundarias.ui.missions.publish.PublishMissionViewModel
import com.groovycow.misionessecundarias.ui.missions.rating.PublisherReputationViewModel
import com.groovycow.misionessecundarias.ui.reports.ReportSheet
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelDialog
import com.groovycow.misionessecundarias.ui.theme.PixelGround
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun MissionDetailRoute(
    missionId: String,
    publisherId: String,
    missionTitle: String,
    missionDescription: String,
    missionDateTime: String?,
    maxParticipants: Int,
    missionCapacityPolicy: String = CapacityPolicy.CERRAR.databaseValue,
    modality: String,
    category: String?,
    requirements: String?,
    missionReward: String?,
    missionStatus: String,
    publisherName: String?,
    approximateZone: String,
    onBack: () -> Unit,
    onManageApplicants: () -> Unit,
    missionMeetingPoint: String? = null,
    onOpenForum: () -> Unit = {},
    onEditMission: () -> Unit = {},
    onPublisherClick: () -> Unit = {},
    onMissionPublished: (Mission) -> Unit = {},
    applicationViewModel: ApplicationViewModel = koinViewModel(),
    reputationViewModel: PublisherReputationViewModel = koinViewModel(),
    arrivalConfirmationViewModel: ArrivalConfirmationViewModel = koinViewModel(),
    publishViewModel: PublishMissionViewModel = koinViewModel(),
) {
    val loadedState by applicationViewModel.uiState.collectAsState()
    val applicationState = loadedState.takeIf { it.missionId == missionId } ?: ApplicationUiState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val canReadExactLocation = applicationState.isAccepted && modality.equals("campo", ignoreCase = true)
    val (exactLocation, retryExactLocation) = rememberExactMissionLocation(missionId, canReadExactLocation, applicationViewModel)
    val reputationState by reputationViewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showReportSheet by remember { mutableStateOf(false) }
    val publishState by publishViewModel.uiState.collectAsState()

    // El botón atrás del sistema vuelve a la pantalla anterior en lugar de cerrar la app.
    BackHandler(onBack = onBack)

    LaunchedEffect(missionId, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            applicationViewModel.loadMission(publisherId, missionId)
        }
    }
    LaunchedEffect(missionId) { publishViewModel.reset() }
    LaunchedEffect(publisherId) {
        reputationViewModel.load(publisherId)
    }
    LaunchedEffect(publishState.publishedMission) {
        publishState.publishedMission?.let { published ->
            onMissionPublished(published)
            publishViewModel.reset()
        }
    }

    MissionDetailScreen(
        missionTitle = missionTitle,
        missionDescription = missionDescription,
        missionDateTime = missionDateTime,
        maxParticipants = maxParticipants,
        missionCapacityPolicy = missionCapacityPolicy,
        modality = modality,
        category = category,
        requirements = requirements,
        missionReward = missionReward,
        missionStatus = missionStatus,
        publisherName = publisherName,
        publisherReputation = reputationState.reputation,
        approximateZone = approximateZone,
        meetingPoint = missionMeetingPoint,
        onOpenPublisherProfile = onPublisherClick,
        onBack = onBack,
        onManageApplicants = onManageApplicants,
        onOpenForum = onOpenForum,
        onEditMission = onEditMission,
        onReportMission =
            if (!applicationState.isCheckingOwnership && !applicationState.isPublisher) {
                { showReportSheet = true }
            } else {
                null
            },
        snackbarHostState = snackbarHostState,
        onPublishMission = { publishViewModel.publishById(missionId) },
        isPublishing = publishState.isPublishing,
        publishError = publishState.error,
        onApply = { applicationViewModel.applyToMission(missionId) },
        onMarkOnWay = { applicationViewModel.markOnWay(missionId) },
        onArrived = { lat, lon -> applicationViewModel.markArrived(missionId, lat, lon) },
        onDismissApplicationMessage = applicationViewModel::dismissMessage,
        applicationState = applicationState,
        exactLocationState = exactLocation,
        onRetryExactLocation = retryExactLocation,
        arrivalConfirmationContent = {
            if (applicationState.isPublisher) {
                ArrivalConfirmationContent(missionId, arrivalConfirmationViewModel)
            }
        },
    )

    if (showReportSheet) {
        ReportSheet(
            target = ReportTarget.Mission(missionId),
            onDismiss = { showReportSheet = false },
            onSent = { message ->
                showReportSheet = false
                scope.launch { snackbarHostState.showSnackbar(message) }
            },
        )
    }
}

@Composable
private fun rememberExactMissionLocation(
    missionId: String,
    enabled: Boolean,
    viewModel: ApplicationViewModel,
): Pair<ExactMissionLocationState, () -> Unit> {
    val lifecycleOwner = LocalLifecycleOwner.current
    var attempt by remember(missionId, enabled) { mutableStateOf(0) }
    var state by remember(missionId, enabled) {
        mutableStateOf<ExactMissionLocationState>(
            if (enabled) ExactMissionLocationState.Loading else ExactMissionLocationState.Unavailable,
        )
    }
    LaunchedEffect(missionId, enabled, attempt, lifecycleOwner, viewModel) {
        if (!enabled) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            state = ExactMissionLocationState.Loading
            try {
                state =
                    viewModel.getExactLocation(missionId).fold(
                        onSuccess = { location ->
                            if (location == null) ExactMissionLocationState.Unavailable else ExactMissionLocationState.Available(location)
                        },
                        onFailure = { ExactMissionLocationState.Error },
                    )
                awaitCancellation()
            } finally {
                state = ExactMissionLocationState.Loading
            }
        }
    }
    return state to { attempt++ }
}

@Composable
private fun ArrivalConfirmationContent(
    missionId: String,
    viewModel: ArrivalConfirmationViewModel,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsState()
    var dismissedIds by remember(missionId) { mutableStateOf(emptySet<String>()) }
    var initialRefreshComplete by remember(missionId, lifecycleOwner, viewModel) { mutableStateOf(false) }

    LaunchedEffect(missionId, lifecycleOwner, viewModel) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            initialRefreshComplete = false
            viewModel.refresh(missionId, reset = true)
            initialRefreshComplete = true
            while (true) {
                delay(ARRIVAL_REFRESH_INTERVAL_MILLIS)
                viewModel.refresh(missionId)
            }
        }
    }

    if (!initialRefreshComplete || state.missionId != missionId || state.isLoading) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = PixelColors.Grass)
        return
    }

    state.confirmedParticipant?.let { Text("Confirmaste la llegada de $it.", style = PixelBodyStyle, color = PixelColors.Grass) }
    if (state.hasLoadError) {
        Text("No pudimos consultar las llegadas. Volveremos a intentarlo.", style = PixelBodyStyle, color = PixelColors.MutedText)
    }

    val request = state.pending.firstOrNull { it.applicationId !in dismissedIds }
    if (request == null) {
        if (state.pending.isNotEmpty()) {
            PixelTextButton(text = "VER LLEGADAS PENDIENTES", onClick = { dismissedIds = emptySet() }, modifier = Modifier.fillMaxWidth())
        }
        return
    }

    val sending = state.confirmingId != null
    val dismiss = {
        if (!sending) {
            dismissedIds = dismissedIds + request.applicationId
            viewModel.dismissConfirmationError()
        }
    }
    PixelDialog(
        title = "CONFIRMAR LLEGADA",
        titleColor = PixelColors.Diamond,
        message = "${request.participantName} marcó «Llegué». ¿Puedes confirmar su llegada?",
        error = state.confirmationError?.takeIf { state.failedApplicationId == request.applicationId },
        onDismiss = dismiss,
    ) {
        PixelTextButton(
            text = if (sending) "CONFIRMANDO..." else "CONFIRMAR LLEGADA",
            onClick = { if (!sending) viewModel.confirm(missionId, request.applicationId) },
            modifier = Modifier.fillMaxWidth(),
            color = PixelColors.Grass,
            textColor = PixelColors.OnGrass,
        )
        PixelTextButton(text = "AHORA NO", onClick = dismiss, modifier = Modifier.fillMaxWidth())
    }
}

private const val ARRIVAL_REFRESH_INTERVAL_MILLIS = 10_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MissionDetailScreen(
    missionTitle: String,
    missionDescription: String,
    missionDateTime: String?,
    maxParticipants: Int,
    missionCapacityPolicy: String = CapacityPolicy.CERRAR.databaseValue,
    modality: String,
    category: String?,
    requirements: String?,
    missionReward: String? = null,
    missionStatus: String = "",
    publisherName: String?,
    publisherReputation: PublisherReputation? = null,
    approximateZone: String,
    onBack: () -> Unit,
    meetingPoint: String? = null,
    onOpenPublisherProfile: () -> Unit = {},
    onManageApplicants: () -> Unit = {},
    onOpenForum: () -> Unit = {},
    onEditMission: () -> Unit = {},
    onReportMission: (() -> Unit)? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onPublishMission: () -> Unit = {},
    isPublishing: Boolean = false,
    publishError: MissionError? = null,
    onApply: () -> Unit = {},
    onMarkOnWay: () -> Unit = {},
    onArrived: (Double?, Double?) -> Unit = { _, _ -> },
    onDismissApplicationMessage: () -> Unit = {},
    applicationState: ApplicationUiState = ApplicationUiState(),
    arrivalConfirmationContent: @Composable () -> Unit = {},
    exactLocationState: ExactMissionLocationState = ExactMissionLocationState.Unavailable,
    onRetryExactLocation: () -> Unit = {},
) {
    val formattedDate = formatMissionDateTime(missionDateTime)
    val exactPoint =
        (exactLocationState as? ExactMissionLocationState.Available)?.location?.point
            ?.takeIf { applicationState.isAccepted && modality.equals("campo", ignoreCase = true) }
    var distanceError by remember(applicationState.missionId) { mutableStateOf<String?>(null) }
    val onValidateArrivalClick =
        rememberArrivalLocationAction(applicationState.missionId, exactPoint, onArrived) { distanceError = it }

    val mode = missionDetailMode(applicationState, missionStatus)
    val isRemote = modality.equals("remota", ignoreCase = true)

    Scaffold(containerColor = PixelColors.Night, snackbarHost = { SnackbarHost(snackbarHostState) }) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            DetailHeader(onBack = onBack, onOpenForum = onOpenForum, onReportMission = onReportMission)
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MissionTitlePanel(missionTitle, isRemote, category, missionStatus.takeIf { applicationState.isPublisher })
                PublisherCard(publisherName, publisherReputation, onOpenPublisherProfile)
                MissionFacts(
                    dateText = formattedDate,
                    maxParticipants = maxParticipants,
                    hasWaitingList = missionCapacityPolicy == CapacityPolicy.LISTA_ESPERA.databaseValue,
                )
                DetailSection("DESCRIPCIÓN", missionDescription)
                DetailSection("VAS A NECESITAR", requirements?.takeIf { it.isNotBlank() } ?: "No hay requerimientos específicos.")
                MissionLocationSection(isRemote, approximateZone, meetingPoint, mode, exactLocationState, onRetryExactLocation)
                RewardPanel(missionReward)
                arrivalConfirmationContent()
                Spacer(modifier = Modifier.height(8.dp))
            }
            MissionActionBar(
                mode = mode,
                state = applicationState,
                canEdit = missionStatus == "Publicada",
                isPublishing = isPublishing,
                publishError = publishError,
                actions =
                    MissionDetailActions(
                        onApply = onApply,
                        onMarkOnWay = onMarkOnWay,
                        onValidateArrival = onValidateArrivalClick,
                        canValidateArrival = exactPoint != null,
                        onManageApplicants = onManageApplicants,
                        onEditMission = onEditMission,
                        onPublishMission = onPublishMission,
                    ),
            )
            PixelGround()
        }
    }

    distanceError?.let { error ->
        PixelDialog(title = "MUY LEJOS", titleColor = PixelColors.Redstone, message = error, onDismiss = { distanceError = null }) {
            PixelTextButton(
                text = "ENTENDIDO",
                onClick = { distanceError = null },
                modifier = Modifier.fillMaxWidth(),
                color = PixelColors.Redstone,
                textColor = PixelColors.OnRedstone,
            )
        }
    }

    applicationState.message?.let { message ->
        PixelDialog(
            title = if (applicationState.isError) "ERROR" else "INFORMACIÓN",
            titleColor = if (applicationState.isError) PixelColors.Redstone else PixelColors.Grass,
            message = message,
            onDismiss = onDismissApplicationMessage,
        ) {
            PixelTextButton(
                text = "ACEPTAR",
                onClick = onDismissApplicationMessage,
                modifier = Modifier.fillMaxWidth(),
                color = PixelColors.Grass,
                textColor = PixelColors.OnGrass,
            )
        }
    }
}

@Composable
private fun DetailHeader(
    onBack: () -> Unit,
    onOpenForum: () -> Unit,
    onReportMission: (() -> Unit)? = null,
) {
    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = PixelColors.Edge)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            "MISIÓN",
            style = PixelTitleStyle,
            color = PixelColors.Text,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        PixelTextButton(text = "FORO", onClick = onOpenForum)
        ReportMissionMenu(onReportMission)
    }
}

/** Menú ⋮ con la opción "Reportar misión" (HU-098); no se muestra al publicador. */
@Composable
private fun ReportMissionMenu(onReportMission: (() -> Unit)?) {
    if (onReportMission == null) return
    var expanded by remember { mutableStateOf(false) }
    Spacer(Modifier.width(8.dp))
    Box {
        PixelButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = "Más opciones", tint = PixelColors.Edge)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Reportar misión") },
                onClick = {
                    expanded = false
                    onReportMission()
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MissionTitlePanel(
    title: String,
    isRemote: Boolean,
    category: String?,
    ownStatus: String?,
) {
    PixelPanel {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DetailTag(if (isRemote) "Remota" else "Campo", if (isRemote) PixelColors.Diamond else PixelColors.Grass)
            category?.takeIf { it.isNotBlank() }?.let { DetailTag(it, PixelColors.Stone) }
            ownStatus?.takeIf { it.isNotBlank() }?.let { DetailTag(it, PixelColors.Gold) }
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = PixelTitleStyle.copy(fontSize = PixelTitleStyle.fontSize * 1.25f), color = PixelColors.Text)
    }
}

@Composable
private fun RewardPanel(reward: String?) {
    PixelPanel {
        Text("RECOMPENSA", style = PixelTitleStyle, color = PixelColors.Gold)
        Spacer(Modifier.height(8.dp))
        Text(reward?.takeIf { it.isNotBlank() } ?: "Sin recompensa.", style = PixelBodyStyle, color = PixelColors.Text)
        Spacer(Modifier.height(8.dp))
        Text(REWARDS_NOTICE_TEXT, style = PixelBodyStyle, color = PixelColors.MutedText)
    }
}
