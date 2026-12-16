package com.groovycow.misionessecundarias.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.AdminMetrics
import com.groovycow.misionessecundarias.domain.model.AdminTimePeriod
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.ui.components.MODERATOR_SIGN_OUT_MESSAGE
import com.groovycow.misionessecundarias.ui.components.MODERATOR_SIGN_OUT_TITLE
import com.groovycow.misionessecundarias.ui.components.ModerationHeader
import com.groovycow.misionessecundarias.ui.components.PixelAccentPanel
import com.groovycow.misionessecundarias.ui.components.PixelActionButton
import com.groovycow.misionessecundarias.ui.components.PixelChip
import com.groovycow.misionessecundarias.ui.components.PixelChipRow
import com.groovycow.misionessecundarias.ui.components.PixelChoiceGroup
import com.groovycow.misionessecundarias.ui.components.PixelLoading
import com.groovycow.misionessecundarias.ui.components.PixelMetaStyle
import com.groovycow.misionessecundarias.ui.components.PixelSection
import com.groovycow.misionessecundarias.ui.components.PixelStatPair
import com.groovycow.misionessecundarias.ui.components.PixelStatTile
import com.groovycow.misionessecundarias.ui.components.PixelStateMessage
import com.groovycow.misionessecundarias.ui.components.SignOutConfirmDialog
import com.groovycow.misionessecundarias.ui.components.formatAppealDate
import com.groovycow.misionessecundarias.ui.components.priorityColor
import com.groovycow.misionessecundarias.ui.moderation.ModeratorSignOutViewModel
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelDialog
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import org.koin.androidx.compose.koinViewModel

/**
 * Pantalla principal del Panel Administrativo de Moderador en estilo Pixel Art Retro (HU-088 a HU-093).
 */
@Composable
fun AdminPanelScreen(
    onBack: () -> Unit,
    onOpenReports: () -> Unit = {},
    onNavigateToReport: (ModerationReport) -> Unit = {},
    onSignedOut: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: AdminPanelViewModel = koinViewModel(),
    onOpenPublicationMetrics: (() -> Unit)? = null,
    onOpenAppeals: (() -> Unit)? = null,
    onOpenPermissions: (() -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsState()
    val signOutViewModel: ModeratorSignOutViewModel = koinViewModel()
    val signOutState by signOutViewModel.uiState.collectAsState()
    LaunchedEffect(signOutViewModel) {
        signOutViewModel.events.collect { onSignedOut() }
    }
    if (signOutState.showConfirm || signOutState.isSigningOut) {
        SignOutConfirmDialog(
            title = MODERATOR_SIGN_OUT_TITLE,
            message = MODERATOR_SIGN_OUT_MESSAGE,
            onConfirm = signOutViewModel::confirm,
            onDismiss = signOutViewModel::dismiss,
            isLoading = signOutState.isSigningOut,
        )
    }
    signOutState.error?.let { message ->
        PixelDialog(
            title = "NO FUE POSIBLE CERRAR SESIÓN",
            titleColor = PixelColors.Redstone,
            message = message,
            onDismiss = signOutViewModel::dismissError,
        ) {
            PixelActionButton("ACEPTAR", signOutViewModel::dismissError)
        }
    }

    val scrollState = rememberScrollState()
    Scaffold(containerColor = PixelColors.Night) { paddingValues ->
        Column(modifier = modifier.fillMaxSize().padding(paddingValues)) {
            ModerationHeader("PANEL DE\nCONTROL", onBack) {
                PixelButton(onClick = viewModel::loadMetrics) {
                    Icon(Icons.Default.Refresh, contentDescription = "Recargar métricas", tint = PixelColors.Edge)
                }
                PixelTextButton("SALIR", signOutViewModel::requestSignOut)
            }
            val contentModifier = Modifier.weight(1f).fillMaxWidth()
            when (val state = uiState) {
                is AdminPanelUiState.Loading -> PixelLoading(contentModifier)
                is AdminPanelUiState.AccessDenied ->
                    PixelStateMessage(
                        title = "Acceso restringido",
                        message = "Esta sección está reservada exclusivamente para personal con rol de Moderador o Administrador.",
                        actionLabel = "Volver",
                        onAction = onBack,
                        modifier = contentModifier,
                    )
                is AdminPanelUiState.Error ->
                    Column(modifier = contentModifier.padding(horizontal = 16.dp)) {
                        PanelShortcuts(onOpenAppeals, onOpenPublicationMetrics, onOpenPermissions)
                        PixelStateMessage(
                            title = "Sin métricas",
                            message = "No se pudieron cargar las métricas operativas.",
                            actionLabel = "Reintentar",
                            onAction = viewModel::loadMetrics,
                        )
                    }
                is AdminPanelUiState.Success ->
                    Column(
                        modifier = contentModifier.verticalScroll(scrollState).padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PanelShortcuts(onOpenAppeals, onOpenPublicationMetrics, onOpenPermissions)
                        PriorityReportsSection(state.metrics.priorityReports, onOpenReports, onNavigateToReport)
                        SummarySection(state.metrics)
                        FiltersSection(
                            selectedPeriod = state.selectedPeriod,
                            selectedCategory = state.selectedCategory,
                            onUpdatePeriod = viewModel::updatePeriod,
                            onUpdateCategory = viewModel::updateCategory,
                        )
                        StatusDistributionSection(state.metrics)
                    }
            }

            PixelGroundFooter(modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/** Accesos a las apelaciones de cuenta y a las métricas agregadas. */
@Composable
private fun PanelShortcuts(
    onOpenAppeals: (() -> Unit)?,
    onOpenPublicationMetrics: (() -> Unit)?,
    onOpenPermissions: (() -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            onOpenAppeals?.let {
                PixelTextButton("APELACIONES", it, Modifier.weight(1f), PixelColors.Gold, PixelColors.OnGold)
            }
            onOpenPublicationMetrics?.let {
                PixelTextButton("MÉTRICAS", it, Modifier.weight(1f), PixelColors.Diamond, PixelColors.OnDiamond)
            }
        }
        onOpenPermissions?.let { PixelActionButton("PERMISOS DE MODERADOR", it) }
    }
}

/** HU-090 y HU-093: reportes prioritarios con acceso directo a su revisión. */
@Composable
private fun PriorityReportsSection(
    reports: List<ModerationReport>,
    onOpenReports: () -> Unit,
    onNavigateToReport: (ModerationReport) -> Unit,
) {
    PixelSection("REQUIEREN ATENCIÓN · ${reports.size}", PixelColors.Redstone)
    if (reports.isEmpty()) {
        PixelPanel {
            Text("No hay reportes prioritarios pendientes en este momento.", style = PixelBodyStyle, color = PixelColors.Text)
        }
    }
    reports.forEach { report ->
        val color = priorityColor(report.reportPriority)
        PixelAccentPanel(color) {
            PixelChipRow {
                PixelChip("Prioridad ${report.priority}", color)
                PixelChip(report.targetType, PixelColors.Diamond)
            }
            Text(report.reason, style = PixelTitleStyle, color = PixelColors.Text)
            report.createdAt?.let { date ->
                Text(formatAppealDate(date), style = PixelMetaStyle, color = PixelColors.MutedText)
            }
            PixelActionButton("REVISAR", { onNavigateToReport(report) }, PixelColors.Gold, PixelColors.OnGold)
        }
    }
    PixelActionButton("VER TODOS LOS REPORTES", onOpenReports)
}

/** HU-088: las seis cifras obligatorias del panel. */
@Composable
private fun SummarySection(metrics: AdminMetrics) {
    PixelSection("RESUMEN")
    PixelStatPair(
        { PixelStatTile(metrics.totalUsers, "Usuarios registrados", PixelColors.MutedText, it) },
        { PixelStatTile(metrics.publishedMissions, "Misiones publicadas", PixelColors.Diamond, it) },
    )
    PixelStatPair(
        { PixelStatTile(metrics.activeMissions, "Misiones activas", PixelColors.Gold, it) },
        { PixelStatTile(metrics.completedMissions, "Misiones completadas", PixelColors.Grass, it) },
    )
    PixelStatPair(
        { PixelStatTile(metrics.pendingReports, "Reportes pendientes", PixelColors.Gold, it) },
        { PixelStatTile(metrics.suspendedMissions, "Misiones suspendidas", PixelColors.Redstone, it) },
    )
}

/** HU-091 y HU-092: filtros por período de tiempo y categoría temática. */
@Composable
private fun FiltersSection(
    selectedPeriod: AdminTimePeriod,
    selectedCategory: String?,
    onUpdatePeriod: (AdminTimePeriod) -> Unit,
    onUpdateCategory: (String?) -> Unit,
) {
    PixelSection("FILTROS")
    PixelPanel {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PixelChoiceGroup(
                label = "Período de tiempo",
                options = AdminTimePeriod.entries.map { it to it.label },
                selected = selectedPeriod,
                onSelect = onUpdatePeriod,
            )
            PixelChoiceGroup(
                label = "Categoría (solo misiones)",
                options = listOf<Pair<String?, String>>(null to "Todas") + MissionCategories.map { it to it },
                selected = selectedCategory,
                onSelect = onUpdateCategory,
            )
        }
    }
}

/** HU-089: distribución de misiones por estado (excluye borradores). */
@Composable
private fun StatusDistributionSection(metrics: AdminMetrics) {
    val total = metrics.statusDistribution.sumOf { it.count }
    PixelSection("MISIONES POR ESTADO")
    PixelPanel {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("No incluye borradores.", style = PixelMetaStyle, color = PixelColors.MutedText)
            metrics.statusDistribution.forEach { item ->
                val ratio = if (total > 0) (item.count.toFloat() / total).coerceIn(0f, 1f) else 0f
                StatusBar(item.status, item.count, ratio)
            }
        }
    }
}

@Composable
private fun StatusBar(
    status: String,
    count: Int,
    ratio: Float,
) {
    val color = statusColor(status)
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(status, style = PixelMetaStyle, color = PixelColors.Text, modifier = Modifier.weight(1f))
            Text(count.toString(), style = PixelMetaStyle, color = color)
        }
        Box(Modifier.fillMaxWidth().height(10.dp).background(PixelColors.Edge)) {
            Box(Modifier.fillMaxWidth(ratio).height(10.dp).background(color))
        }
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
                    .background(PixelColors.Grass),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .background(Color(0xFF6B4A2F)),
        )
    }
}

private fun statusColor(status: String): Color =
    when (status) {
        "Publicada" -> PixelColors.Diamond
        "Asignada", "En progreso", "Reportada" -> PixelColors.Gold
        "Completada" -> PixelColors.Grass
        "Suspendida" -> PixelColors.Redstone
        else -> PixelColors.Stone
    }

private val MissionCategories = listOf("Ecológica", "Social", "Educación", "Tecnología", "Mascotas")
