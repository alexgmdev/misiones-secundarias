package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.ui.components.ModerationHeader
import com.groovycow.misionessecundarias.ui.components.PixelAccentPanel
import com.groovycow.misionessecundarias.ui.components.PixelChip
import com.groovycow.misionessecundarias.ui.components.PixelChipRow
import com.groovycow.misionessecundarias.ui.components.PixelData
import com.groovycow.misionessecundarias.ui.components.PixelLoading
import com.groovycow.misionessecundarias.ui.components.PixelQuote
import com.groovycow.misionessecundarias.ui.components.PixelSection
import com.groovycow.misionessecundarias.ui.components.PixelStateMessage
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ReportedMissionDetailScreen(
    report: ModerationReport,
    onBack: () -> Unit,
    viewModel: ReportedMissionDetailViewModel = koinViewModel(key = "reported-mission-${report.id}") { parametersOf(report) },
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(report.id) { viewModel.load() }

    Scaffold(containerColor = PixelColors.Night) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ModerationHeader("AUDITORÍA\nDE MISIÓN", onBack)
            val contentModifier = Modifier.weight(1f).fillMaxWidth()
            when (val current = state) {
                ReportedMissionDetailUiState.Loading -> PixelLoading(contentModifier)

                ReportedMissionDetailUiState.AccessDenied ->
                    PixelStateMessage(
                        title = "Acceso restringido",
                        message = "Esta vista está disponible únicamente para moderadores autorizados.",
                        actionLabel = "Volver",
                        onAction = onBack,
                        modifier = contentModifier,
                    )

                is ReportedMissionDetailUiState.Error ->
                    PixelStateMessage(
                        title = "No se pudo cargar",
                        message =
                            if (current.error == ModerationError.NoConnection) {
                                "Revisa tu conexión e inténtalo de nuevo."
                            } else {
                                "Ocurrió un error al consultar la misión reportada."
                            },
                        actionLabel = "Reintentar",
                        onAction = viewModel::load,
                        modifier = contentModifier,
                    )

                is ReportedMissionDetailUiState.Success -> {
                    val mission = current.mission
                    if (mission == null) {
                        PixelStateMessage(
                            title = "Misión no disponible",
                            message = "La misión ya no está publicada o no se encontró su contenido.",
                            actionLabel = "Volver a reportes",
                            onAction = onBack,
                            modifier = contentModifier,
                        )
                    } else {
                        MissionAuditContent(report, mission, viewModel::markMissionSuspended, contentModifier)
                    }
                }
            }
        }
    }
}

@Composable
private fun MissionAuditContent(
    report: ModerationReport,
    mission: Mission,
    onSuspended: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ReportContextCard(report) }
        item { PixelSection("ESTE REPORTE") }
        item {
            PixelAccentPanel(PixelColors.Gold) {
                ReportStatusAction(report)
                DismissReportAction(report)
            }
        }
        if (mission.status != "Suspendida") {
            item { PixelSection("ACCIÓN SOBRE LA MISIÓN", PixelColors.Redstone) }
            item { ReportedMissionVisibilityAction(report = report, isHidden = mission.moderationHidden) }
            item {
                PixelAccentPanel(PixelColors.Redstone) {
                    ReportedMissionSuspensionAction(report = report, isSuspended = false, onSuspended = onSuspended)
                }
            }
        }
        item { PixelSection("CONTENIDO PUBLICADO") }
        item { PublishedMissionCard(mission) }
    }
}

@Composable
private fun ReportContextCard(report: ModerationReport) {
    PixelAccentPanel(PixelColors.Redstone) {
        PixelChipRow { PixelChip("Denuncia #${report.id.takeLast(8)}", PixelColors.Redstone) }
        PixelData("Motivo del reporte", report.reason)
        PixelQuote("TEXTO DE LA DENUNCIA", report.details?.takeIf(String::isNotBlank) ?: "No se agregó texto adicional.")
    }
}

@Composable
private fun PublishedMissionCard(mission: Mission) {
    PixelAccentPanel(PixelColors.Slot) {
        Text(mission.title, style = PixelTitleStyle, color = PixelColors.Text)
        PixelChipRow {
            PixelChip(mission.status, PixelColors.Grass)
            mission.category?.takeIf(String::isNotBlank)?.let { PixelChip(it, PixelColors.Diamond) }
            PixelChip(mission.modality, PixelColors.Stone)
        }
        mission.description.takeIf(String::isNotBlank)?.let { PixelQuote("DESCRIPCIÓN", it) }
        PixelData("Publicada por", mission.publisherProfile?.fullName)
        PixelData("Fecha", mission.dateTime?.replace('T', ' ')?.take(16) ?: "Fecha por consensuar en foro")
        PixelData("Ubicación aproximada", mission.location)
        PixelData("Punto de encuentro", mission.meetingPoint)
        PixelData("Requisitos", mission.requirements)
        PixelData("Recompensa", mission.reward)
        PixelData("Cupos", mission.maxParticipants.toString())
    }
}
