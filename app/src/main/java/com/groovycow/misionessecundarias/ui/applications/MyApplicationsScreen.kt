package com.groovycow.misionessecundarias.ui.applications

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.domain.model.MyApplication
import com.groovycow.misionessecundarias.domain.model.pauseNotice
import com.groovycow.misionessecundarias.ui.missions.live.SolverLiveActions
import com.groovycow.misionessecundarias.ui.missions.rating.RatePublisherViewModel
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Cada cuánto el postulante consulta si el publicador puso la misión en pausa. */
private const val PAUSE_REFRESH_MILLIS = 10_000L

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("CyclomaticComplexMethod")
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
    val rateState by rateViewModel.uiState.collectAsState()
    val verificationState by verificationViewModel.uiState.collectAsState()
    var verifiedMissionIds by remember { mutableStateOf(emptySet<String>()) }

    LaunchedEffect(verificationState.missionId, verificationState.isVerified) {
        val missionId = verificationState.missionId
        if (missionId != null && verificationState.isVerified) {
            verifiedMissionIds = verifiedMissionIds + missionId
        }
    }
    var applicationToCancel by remember { mutableStateOf<MyApplication?>(null) }
    var summaryMissionId by remember { mutableStateOf<String?>(null) }
    var showMyStrikes by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadApplications()
        while (true) {
            delay(PAUSE_REFRESH_MILLIS)
            viewModel.refreshPauses()
        }
    }

    Scaffold(
        containerColor = SandBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Estado de las misiones",
                        color = ForestGreen,
                        fontWeight = FontWeight.ExtraBold,
                    )
                },
                actions = {
                    TextButton(onClick = onMyMissions) {
                        Text("Mis misiones", color = RiverTeal, fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = EarthOrange,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SandBackground),
            )
        },
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp),
        ) {
            TextButton(onClick = { showMyStrikes = true }, modifier = Modifier.align(Alignment.End)) {
                Text("Mis Strikes", color = RiverTeal)
            }

            when {
                uiState.isLoading -> {
                    GameStateMessage(
                        message = "Estoy buscando tus misiones...",
                        showProgress = true,
                    )
                }

                uiState.error != null -> {
                    GameStateMessage(
                        message = uiState.error!!,
                        accentColor = AlertCoral,
                    )
                }

                uiState.applications.isEmpty() -> {
                    EmptyApplicationsState(onExploreMissions = onExploreMissions)
                }

                else -> {
                    MissionGuide(
                        message = "Estas son las misiones en las que participas o esperas respuesta.",
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(uiState.applications, key = { it.id }) { application ->
                            ApplicationStatusCard(
                                application = application,
                                isCancelling = uiState.cancellingApplicationId == application.id,
                                onCancel = { applicationToCancel = application },
                                onRate = { rateViewModel.open(application.missionId) },
                                onVerify = { verificationViewModel.open(application.missionId) },
                                onOpenSummary = { summaryMissionId = application.missionId },
                                refreshAfterVerification = application.missionId in verifiedMissionIds,
                                pauseNotice = pauseNotice(uiState.activePauses[application.missionId].orEmpty()),
                                onLeftMission = onLeftMission,
                            )
                        }
                        item { Spacer(modifier = Modifier.height(12.dp)) }
                    }
                }
            }
        }
    }

    applicationToCancel?.let { application ->
        AlertDialog(
            onDismissRequest = { applicationToCancel = null },
            containerColor = CreamSurface,
            title = {
                Text("Confirmar retiro", color = ForestGreen, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    if (application.status == "Aceptado") {
                        "¿Deseas salir de la misión ${application.mission.title}?"
                    } else {
                        "¿Deseas cancelar tu postulación a ${application.mission.title}?"
                    },
                    color = BarkBrown,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.cancelApplication(application.id)
                        applicationToCancel = null
                    },
                ) {
                    Text("Confirmar", color = EarthOrange, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { applicationToCancel = null }) {
                    Text("Volver", color = ForestGreen)
                }
            },
        )
    }

    DisposableEffect(verificationViewModel) {
        onDispose { verificationViewModel.clear() }
    }
    MissionCompletionVerificationDialog(verificationViewModel)
    if (showMyStrikes) MyStrikesDialog(onDismiss = { showMyStrikes = false })
    summaryMissionId?.let { missionId ->
        PostMissionSummaryDialog(missionId, viewModel::loadPostMissionSummary) { summaryMissionId = null }
    }

    rateState.missionId?.let {
        AlertDialog(
            onDismissRequest = { if (!rateState.isSubmitting) rateViewModel.dismiss() },
            containerColor = CreamSurface,
            title = {
                Text(
                    text = if (rateState.isCompleted) "¡Gracias!" else "Calificar publicador",
                    color = ForestGreen,
                    fontWeight = FontWeight.ExtraBold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!rateState.isCompleted) {
                        Text("¿Cómo fue el desempeño del publicador?", color = BarkBrown)
                        StarSelector(
                            selected = rateState.stars,
                            enabled = !rateState.isSubmitting,
                            onSelect = rateViewModel::selectStars,
                        )
                    }
                    rateState.message?.let { message ->
                        Text(
                            text = message,
                            color = if (rateState.isError) AlertCoral else ForestGreen,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            },
            confirmButton = {
                if (rateState.isCompleted) {
                    TextButton(onClick = rateViewModel::dismiss) {
                        Text("Cerrar", color = ForestGreen, fontWeight = FontWeight.Bold)
                    }
                } else {
                    TextButton(
                        onClick = rateViewModel::submit,
                        enabled = !rateState.isSubmitting,
                    ) {
                        Text(
                            text = if (rateState.isSubmitting) "Enviando..." else "Enviar",
                            color = ForestGreen,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            },
            dismissButton =
                if (rateState.isCompleted) {
                    null
                } else {
                    {
                        TextButton(onClick = rateViewModel::dismiss) {
                            Text("Cancelar", color = BarkBrown)
                        }
                    }
                },
        )
    }

    val noticeMessage = uiState.actionMessage ?: uiState.error
    noticeMessage?.let { message ->
        val isError = uiState.error != null || uiState.isActionError
        AlertDialog(
            onDismissRequest = viewModel::dismissNotice,
            containerColor = CreamSurface,
            title = {
                Text(
                    text = if (isError) "Aviso" else "Operación exitosa",
                    color = if (isError) AlertCoral else ForestGreen,
                    fontWeight = FontWeight.ExtraBold,
                )
            },
            text = { Text(message, color = BarkBrown) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissNotice) {
                    Text("Aceptar", color = ForestGreen, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
private fun MissionCompletionVerificationDialog(viewModel: MissionCompletionVerificationViewModel) {
    val state by viewModel.uiState.collectAsState()
    if (state.missionId == null) return

    AlertDialog(
        onDismissRequest = viewModel::dismiss,
        title = { Text("Validar participación") },
        text = {
            if (state.isVerified) {
                Text("Tu participación quedó acreditada.")
            } else {
                OutlinedTextField(
                    value = state.code,
                    onValueChange = viewModel::changeCode,
                    label = { Text("Código de verificación") },
                    singleLine = true,
                    enabled = !state.isSubmitting,
                    isError = state.error != null,
                    supportingText = {
                        when (state.error) {
                            VerificationError.REJECTED -> Text("No se pudo validar el código para esta misión.")
                            VerificationError.REQUEST_FAILED -> Text("No se pudo consultar el servidor. Inténtalo de nuevo.")
                            null -> Unit
                        }
                    },
                )
            }
        },
        confirmButton = {
            if (state.isVerified) {
                TextButton(onClick = viewModel::dismiss) { Text("Cerrar") }
            } else {
                TextButton(
                    onClick = viewModel::submit,
                    enabled = state.code.isNotBlank() && !state.isSubmitting,
                ) {
                    Text(if (state.isSubmitting) "Validando…" else "Validar")
                }
            }
        },
        dismissButton = {
            if (!state.isVerified) {
                TextButton(onClick = viewModel::dismiss, enabled = !state.isSubmitting) { Text("Volver") }
            }
        },
    )
}

@Composable
private fun EmptyApplicationsState(onExploreMissions: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MissionGuide(
            message = "Tu lista está vacía. ¡Encuentra una misión y comienza tu aventura!",
        )
        Spacer(modifier = Modifier.height(32.dp))
        Text(
            text = "Todavía no tienes misiones",
            style = MaterialTheme.typography.headlineSmall,
            color = ForestGreen,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Explora actividades comunitarias en Cali y postúlate a la que más te inspire.",
            color = BarkBrown,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onExploreMissions,
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = LeafGreen,
                    contentColor = CreamSurface,
                ),
            shape = RoundedCornerShape(14.dp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(58.dp),
        ) {
            Text("Explorar misiones", fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun GameStateMessage(
    message: String,
    accentColor: Color = RiverTeal,
    showProgress: Boolean = false,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MissionGuide(message = message, accentColor = accentColor)
        if (showProgress) {
            Spacer(modifier = Modifier.height(36.dp))
            CircularProgressIndicator(color = RiverTeal)
        }
    }
}

@Composable
private fun MissionGuide(
    message: String,
    accentColor: Color = RiverTeal,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GuideAvatar(accentColor = accentColor)
        Spacer(modifier = Modifier.width(10.dp))
        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(3.dp, accentColor),
            colors = CardDefaults.cardColors(containerColor = CreamSurface),
        ) {
            Text(
                text = message,
                modifier = Modifier.padding(16.dp),
                color = BarkBrown,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun GuideAvatar(accentColor: Color) {
    Box(
        modifier = Modifier.size(76.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2
            drawCircle(color = SunYellow, radius = radius)
            drawCircle(color = accentColor, radius = radius * 0.8f)
            drawCircle(color = CreamSurface, radius = radius * 0.62f)
        }
        Icon(
            Icons.Default.Person,
            contentDescription = null,
            tint = ForestGreen,
            modifier = Modifier.size(42.dp),
        )
    }
}

@Composable
@Suppress("CyclomaticComplexMethod")
private fun ApplicationStatusCard(
    application: MyApplication,
    isCancelling: Boolean,
    onCancel: () -> Unit,
    onRate: () -> Unit,
    onVerify: () -> Unit,
    onOpenSummary: () -> Unit,
    refreshAfterVerification: Boolean,
    pauseNotice: String? = null,
    onLeftMission: (String) -> Unit = {},
) {
    val statusStyle = resolveStatusStyle(application.status)
    val formattedDate = formatMissionDate(application.mission.dateTime)
    val canCancel = isApplicationCancellable(application)
    val canRate = application.status == "Aceptado" && application.mission.status == "Completada"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = statusStyle.background),
        border = BorderStroke(3.dp, statusStyle.accent),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = application.mission.title,
                    color = ForestGreen,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = statusStyle.label,
                    color = statusStyle.accent,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = formattedDate,
                color = BarkBrown,
                style = MaterialTheme.typography.bodyMedium,
            )

            pauseNotice?.let { notice ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = notice,
                    color = ForestGreen,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.labelLarge,
                    modifier =
                        Modifier
                            .background(CreamSurface, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            SolverLiveActions(application, onLeftMission)

            if (canCancel) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onCancel,
                    enabled = !isCancelling,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(2.dp, statusStyle.accent),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ForestGreen),
                ) {
                    if (isCancelling) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = statusStyle.accent,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            text =
                                if (application.status == "Aceptado") {
                                    "Salir de la misión"
                                } else {
                                    "Cancelar postulación"
                                },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (canRate) {
                Spacer(modifier = Modifier.height(12.dp))
                ParticipantReflectionSection(
                    missionId = application.missionId,
                    refreshAfterVerification = refreshAfterVerification,
                    onVerify = onVerify,
                    onOpenSummary = onOpenSummary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onRate,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = ForestGreen,
                            contentColor = CreamSurface,
                        ),
                ) {
                    Text("Calificar publicador", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

private data class StatusStyle(
    val accent: Color,
    val background: Color,
    val label: String,
)

private fun resolveStatusStyle(status: String): StatusStyle {
    val label = applicationStatusLabel(status)
    return when (status) {
        "Aceptado" -> StatusStyle(LeafGreen, LightLeaf, label)
        "Rechazado", "Cancelada por moderación", "Abandonado" -> StatusStyle(AlertCoral, LightCoral, label)
        else -> StatusStyle(EarthOrange, LightEarth, label)
    }
}

private fun formatMissionDate(dateTimeIso: String?): String {
    if (dateTimeIso == null) return "Fecha por consensuar en foro"
    return runCatching {
        OffsetDateTime.parse(dateTimeIso).format(
            DateTimeFormatter.ofPattern("d 'de' MMMM 'a las' HH:mm", Locale("es", "CO")),
        )
    }.getOrDefault(dateTimeIso)
}

private fun isApplicationCancellable(application: MyApplication): Boolean =
    runCatching {
        val missionHasNotStarted =
            application.mission.dateTime?.let { dateTime ->
                OffsetDateTime.parse(dateTime).isAfter(OffsetDateTime.now())
            } ?: true
        val cancellableMission =
            application.mission.status == "Publicada" ||
                application.mission.status == "Asignada"
        val cancellableApplication =
            application.status == "Postulado" ||
                application.status == "Aceptado"
        missionHasNotStarted && cancellableMission && cancellableApplication
    }.getOrDefault(false)

@Composable
private fun StarSelector(
    selected: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (star in 1..5) {
            Text(
                text = "★",
                fontSize = 36.sp,
                color = if (star <= selected) SunYellow else Color(0xFFD9D3C7),
                modifier = Modifier.clickable(enabled = enabled) { onSelect(star) },
            )
        }
    }
}

private val ForestGreen = Color(0xFF214E34)
private val LeafGreen = Color(0xFF64A95C)
private val LightLeaf = Color(0xFFDCEFD3)
private val RiverTeal = Color(0xFF38A89D)
private val EarthOrange = Color(0xFFE58A3A)
private val LightEarth = Color(0xFFFFE2C2)
private val SunYellow = Color(0xFFF2C94C)
private val SandBackground = Color(0xFFF7F3E8)
private val CreamSurface = Color(0xFFFFFCF3)
private val BarkBrown = Color(0xFF594A3C)
private val AlertCoral = Color(0xFFE85D3F)
private val LightCoral = Color(0xFFFFDDD4)
