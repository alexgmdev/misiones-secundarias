package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportedMissionDetailScreen(
    report: ModerationReport,
    onBack: () -> Unit,
    viewModel: ReportedMissionDetailViewModel = koinViewModel(key = "reported-mission-${report.id}") { parametersOf(report) },
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(report.id) { viewModel.load() }

    Scaffold(
        containerColor = ModerationSand,
        topBar = {
            TopAppBar(
                title = { Text("Auditoría de misión", color = ModerationForest, fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = ModerationForest)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ModerationSand),
            )
        },
    ) { padding ->
        when (val current = state) {
            ReportedMissionDetailUiState.Loading ->
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = ModerationForest)
                }

            ReportedMissionDetailUiState.AccessDenied ->
                DetailMessage(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    title = "Acceso restringido",
                    message = "Esta vista está disponible únicamente para moderadores autorizados.",
                    actionLabel = "Volver",
                    onAction = onBack,
                )

            is ReportedMissionDetailUiState.Error ->
                DetailMessage(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    title = "No se pudo cargar la auditoría",
                    message =
                        if (current.error == com.groovycow.misionessecundarias.domain.model.ModerationError.NoConnection) {
                            "Revisa tu conexión e inténtalo de nuevo."
                        } else {
                            "Ocurrió un error al consultar la misión reportada."
                        },
                    actionLabel = "Reintentar",
                    onAction = viewModel::load,
                )

            is ReportedMissionDetailUiState.Success -> {
                val mission = current.mission
                if (mission == null) {
                    DetailMessage(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        title = "Misión no disponible",
                        message = "La misión ya no está publicada o no se encontró su contenido.",
                        actionLabel = "Volver a reportes",
                        onAction = onBack,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item { ReportContextCard(report) }
                        if (mission.status != "Suspendida") {
                            item {
                                ContextCard(title = "Acción preventiva") {
                                    ReportedMissionVisibilityAction(
                                        report = report,
                                        isHidden = mission.moderationHidden,
                                    )
                                }
                            }
                            item {
                                ContextCard(title = "Resolución de moderación") {
                                    ReportedMissionSuspensionAction(
                                        report = report,
                                        isSuspended = false,
                                        onSuspended = viewModel::markMissionSuspended,
                                    )
                                }
                            }
                        }
                        item { PublishedMissionCard(mission) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportContextCard(report: ModerationReport) {
    ContextCard(title = "Denuncia") {
        DetailField("Motivo del reporte", report.reason)
        Spacer(Modifier.height(10.dp))
        DetailField("Texto de la denuncia", report.details?.takeIf(String::isNotBlank) ?: "No se agregó texto adicional.")
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Reporte #${report.id.takeLast(8)}", style = MaterialTheme.typography.labelMedium, color = ModerationBrown)
        }
        ReportStatusAction(report)
        Spacer(Modifier.height(10.dp))
        DismissReportAction(report)
    }
}

@Composable
private fun PublishedMissionCard(mission: Mission) {
    ContextCard(title = "Contenido publicado de la misión") {
        Text(mission.title, style = MaterialTheme.typography.titleLarge, color = ModerationForest, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        DetailField("Descripción", mission.description)
        DetailField("Categoría", mission.category)
        DetailField("Requisitos", mission.requirements)
        DetailField("Modalidad", mission.modality)
        DetailField(
            "Fecha",
            mission.dateTime?.replace('T', ' ')?.take(16) ?: "Fecha por consensuar en foro",
        )
        DetailField("Ubicación aproximada", mission.location)
        DetailField("Punto de encuentro", mission.meetingPoint)
        DetailField("Recompensa", mission.reward)
        DetailField("Cupos", mission.maxParticipants.toString())
        DetailField("Publicada por", mission.publisherProfile?.fullName)
        DetailField("Estado actual", mission.status)
    }
}

@Composable
private fun ContextCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = ModerationCream),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ModerationForest, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun DetailField(
    label: String,
    value: String?,
) {
    value?.takeIf(String::isNotBlank)?.let {
        Column(modifier = Modifier.padding(bottom = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = ModerationBrown, fontWeight = FontWeight.Bold)
            Text(it, style = MaterialTheme.typography.bodyMedium, color = ModerationForest)
        }
    }
}

@Composable
private fun DetailMessage(
    modifier: Modifier,
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = ModerationForest,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = ModerationBrown, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(containerColor = ModerationForest),
        ) {
            if (actionLabel == "Reintentar") {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
            }
            Text(actionLabel)
        }
    }
}

private val ModerationForest = Color(0xFF214E34)
private val ModerationSand = Color(0xFFF7F3E8)
private val ModerationCream = Color(0xFFFFFCF3)
private val ModerationBrown = Color(0xFF594A3C)
