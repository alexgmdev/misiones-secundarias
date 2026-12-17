package com.groovycow.misionessecundarias.ui.applications

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.MyApplication
import com.groovycow.misionessecundarias.domain.model.pauseNotice
import com.groovycow.misionessecundarias.ui.missions.rating.RatePublisherViewModel
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelGround
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

/** Cada cuánto el postulante consulta si el publicador puso la misión en pausa. */
private const val PAUSE_REFRESH_MILLIS = 10_000L

/** Pantalla "Mis misiones" del solucionador. */
@Suppress("CyclomaticComplexMethod", "UNUSED_PARAMETER")
@Composable
fun MyApplicationsScreen(
    onBack: () -> Unit,
    onExploreMissions: () -> Unit = {},
    onMyMissions: () -> Unit = {},
    onLeftMission: (String) -> Unit = {},
    viewModel: MyApplicationsViewModel = koinViewModel(),
    rateViewModel: RatePublisherViewModel = koinViewModel(),
    verificationViewModel: MissionCompletionVerificationViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    ApplicationActionFeedback(viewModel, snackbarHostState)
    val verificationState by verificationViewModel.uiState.collectAsState()
    var verifiedMissionIds by remember { mutableStateOf(emptySet<String>()) }
    var applicationToCancel by remember { mutableStateOf<MyApplication?>(null) }
    var summaryMissionId by remember { mutableStateOf<String?>(null) }
    var showMyStrikes by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(MyMissionsTab.ACTIVE) }

    LaunchedEffect(verificationState.missionId, verificationState.isVerified) {
        val missionId = verificationState.missionId
        if (missionId != null && verificationState.isVerified) {
            verifiedMissionIds = verifiedMissionIds + missionId
        }
    }
    LaunchedEffect(Unit) {
        viewModel.loadApplications()
        while (true) {
            delay(PAUSE_REFRESH_MILLIS)
            viewModel.refreshPauses()
        }
    }

    val grouped = uiState.applications.groupByMyMissionsTab()
    val showEmpty = !uiState.isLoading && uiState.error == null && uiState.applications.isEmpty()

    Scaffold(
        containerColor = PixelColors.Night,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(data, containerColor = PixelColors.Panel, contentColor = PixelColors.Text)
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            MyMissionsHeader(onBack = onBack, onStrikes = { showMyStrikes = true })
            Column(
                modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    uiState.isLoading -> LoadingPanel()
                    uiState.error != null -> ApplicationsLoadError(uiState.error.orEmpty(), viewModel::loadApplications)
                    showEmpty -> EmptyApplicationsState(onExploreMissions)
                    else -> {
                        MissionGuideBubble(tab.guide)
                        MyMissionsTabs(grouped, tab) { tab = it }
                        MyMissionsList(
                            applications = grouped.getValue(tab),
                            tab = tab,
                            uiState = uiState,
                            verifiedMissionIds = verifiedMissionIds,
                            onCancel = { applicationToCancel = it },
                            onRate = { rateViewModel.open(it.missionId) },
                            onVerify = { verificationViewModel.open(it.missionId) },
                            onOpenSummary = { summaryMissionId = it.missionId },
                            onLeftMission = onLeftMission,
                        )
                    }
                }
            }
            if (!showEmpty) ExploreBar(onExploreMissions)
            PixelGround()
        }
    }

    MyMissionsDialogs(
        viewModel = viewModel,
        rateViewModel = rateViewModel,
        verificationViewModel = verificationViewModel,
        applicationToCancel = applicationToCancel,
        onClearCancel = { applicationToCancel = null },
        summaryMissionId = summaryMissionId,
        onClearSummary = { summaryMissionId = null },
        showMyStrikes = showMyStrikes,
        onClearStrikes = { showMyStrikes = false },
    )
}

@Composable
private fun MyMissionsDialogs(
    viewModel: MyApplicationsViewModel,
    rateViewModel: RatePublisherViewModel,
    verificationViewModel: MissionCompletionVerificationViewModel,
    applicationToCancel: MyApplication?,
    onClearCancel: () -> Unit,
    summaryMissionId: String?,
    onClearSummary: () -> Unit,
    showMyStrikes: Boolean,
    onClearStrikes: () -> Unit,
) {
    val rateState by rateViewModel.uiState.collectAsState()

    applicationToCancel?.let { application ->
        WithdrawDialog(
            application = application,
            onConfirm = {
                viewModel.cancelApplication(application.id)
                onClearCancel()
            },
            onDismiss = onClearCancel,
        )
    }
    DisposableEffect(verificationViewModel) {
        onDispose { verificationViewModel.clear() }
    }
    MissionCompletionVerificationDialog(verificationViewModel)
    if (showMyStrikes) MyStrikesDialog(onDismiss = onClearStrikes)
    summaryMissionId?.let { missionId ->
        PostMissionSummaryDialog(missionId, viewModel::loadPostMissionSummary) { onClearSummary() }
    }
    if (rateState.missionId != null) {
        RatePublisherDialog(rateState, rateViewModel::selectStars, rateViewModel::submit, rateViewModel::dismiss)
    }
}

@Composable
private fun ApplicationActionFeedback(
    viewModel: MyApplicationsViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val view = LocalView.current
    LaunchedEffect(viewModel, snackbarHostState, view) {
        viewModel.uiState
            .map { state -> state.actionMessage?.let { it to state.isActionError } }
            .distinctUntilChanged()
            .filterNotNull()
            .collectLatest { (message, isError) ->
                viewModel.dismissNotice()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val feedback = if (isError) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.CONFIRM
                    view.performHapticFeedback(feedback)
                }
                snackbarHostState.showSnackbar(message, withDismissAction = true)
            }
    }
}

@Composable
private fun MyMissionsHeader(
    onBack: () -> Unit,
    onStrikes: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = PixelColors.Edge)
        }
        Spacer(Modifier.width(12.dp))
        Text("MIS MISIONES", style = PixelTitleStyle, color = PixelColors.Text, modifier = Modifier.weight(1f))
        PixelTextButton("STRIKES", onStrikes, color = PixelColors.Gold, textColor = PixelColors.OnGold)
    }
}

@Composable
private fun MissionGuideBubble(message: String) {
    PixelPanel(color = PixelColors.Slot) {
        Text(message, style = PixelBodyStyle, color = PixelColors.Text)
    }
}

@Composable
private fun MyMissionsTabs(
    grouped: Map<MyMissionsTab, List<MyApplication>>,
    selected: MyMissionsTab,
    onSelect: (MyMissionsTab) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MyMissionsTab.entries.forEach { tab ->
            val on = tab == selected
            val color =
                when {
                    !on -> PixelColors.Panel
                    tab == MyMissionsTab.ACTIVE -> PixelColors.Grass
                    tab == MyMissionsTab.WAITING -> PixelColors.Gold
                    else -> PixelColors.Stone
                }
            val textColor = if (on) PixelColors.Edge else PixelColors.Text
            PixelButton(onClick = { onSelect(tab) }, modifier = Modifier.weight(1f), color = color) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(tab.label, style = PixelBodyStyle, color = textColor, textAlign = TextAlign.Center)
                    Text(grouped.getValue(tab).size.toString(), style = PixelTitleStyle, color = textColor)
                }
            }
        }
    }
}

@Composable
private fun MyMissionsList(
    applications: List<MyApplication>,
    tab: MyMissionsTab,
    uiState: MyApplicationsUiState,
    verifiedMissionIds: Set<String>,
    onCancel: (MyApplication) -> Unit,
    onRate: (MyApplication) -> Unit,
    onVerify: (MyApplication) -> Unit,
    onOpenSummary: (MyApplication) -> Unit,
    onLeftMission: (String) -> Unit,
) {
    if (applications.isEmpty()) {
        MyMissionsEmptyTab(tab)
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(applications, key = { it.id }) { application ->
            MyMissionCard(
                application = application,
                actions =
                    MyMissionCardActions(
                        isCancelling = uiState.cancellingApplicationId == application.id,
                        onCancel = { onCancel(application) },
                        onRate = { onRate(application) },
                        onVerify = { onVerify(application) },
                        onOpenSummary = { onOpenSummary(application) },
                        refreshAfterVerification = application.missionId in verifiedMissionIds,
                        onLeftMission = onLeftMission,
                    ),
                pauseNotice = pauseNotice(uiState.activePauses[application.missionId].orEmpty()),
            )
        }
    }
}

@Composable
private fun LoadingPanel() {
    PixelPanel(modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        Text("Estoy buscando tus misiones...", style = PixelBodyStyle, color = PixelColors.Text)
        Spacer(Modifier.height(16.dp))
        Spacer(Modifier.fillMaxWidth(0.60f).height(14.dp).background(PixelColors.Slot))
        Spacer(Modifier.height(10.dp))
        Spacer(Modifier.fillMaxWidth(0.85f).height(10.dp).background(PixelColors.Slot))
        Spacer(Modifier.height(8.dp))
        Spacer(Modifier.fillMaxWidth(0.45f).height(10.dp).background(PixelColors.Slot))
    }
}

@Composable
private fun ApplicationsLoadError(
    message: String,
    onRetry: () -> Unit,
) {
    PixelPanel {
        Text(
            message,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = PixelBodyStyle,
            color = PixelColors.Text,
        )
        Spacer(Modifier.height(12.dp))
        PixelTextButton("REINTENTAR", onRetry, color = PixelColors.Redstone, textColor = PixelColors.OnRedstone)
    }
}

@Composable
private fun EmptyApplicationsState(onExploreMissions: () -> Unit) {
    PixelPanel {
        Text("TODAVÍA NO TIENES MISIONES", style = PixelTitleStyle, color = PixelColors.Gold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Explora actividades comunitarias en Cali y postúlate a la que más te inspire.",
            style = PixelBodyStyle,
            color = PixelColors.Text,
        )
        Spacer(Modifier.height(16.dp))
        PixelTextButton("EXPLORAR MISIONES", onExploreMissions, Modifier.fillMaxWidth(), PixelColors.Grass, PixelColors.OnGrass)
    }
}

/** Acción fija al pie para buscar más misiones. */
@Composable
private fun ExploreBar(onExploreMissions: () -> Unit) {
    PixelTextButton(
        text = "BUSCAR MÁS MISIONES",
        onClick = onExploreMissions,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        color = PixelColors.Grass,
        textColor = PixelColors.OnGrass,
    )
}
