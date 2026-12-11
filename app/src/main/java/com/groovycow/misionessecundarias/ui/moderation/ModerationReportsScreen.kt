package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ReportPriority
import com.groovycow.misionessecundarias.domain.model.ReportSortOrder
import com.groovycow.misionessecundarias.domain.model.ReportStatus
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
import com.groovycow.misionessecundarias.ui.components.PixelStatPair
import com.groovycow.misionessecundarias.ui.components.PixelStatTile
import com.groovycow.misionessecundarias.ui.components.PixelStateMessage
import com.groovycow.misionessecundarias.ui.components.SignOutConfirmDialog
import com.groovycow.misionessecundarias.ui.components.formatAppealDate
import com.groovycow.misionessecundarias.ui.components.priorityColor
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelDialog
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import org.koin.androidx.compose.koinViewModel

/**
 * Pantalla de Gestión y Cola de Reportes de Moderación (HU - Moderación y Seguridad).
 *
 * Permite filtrar y ordenar las denuncias activas, desplegando prioritariamente las denuncias urgentes ('Prioridad Alta').
 */
@Composable
fun ModerationReportsScreen(
    onBack: () -> Unit,
    onOpenReport: (ModerationReport) -> Unit,
    onSignedOut: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ModerationReportsViewModel = koinViewModel(),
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

    // Fuera del `when`: al cambiar un filtro la cola recarga y conserva posición y panel abierto.
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    Scaffold(containerColor = PixelColors.Night) { paddingValues ->
        Column(modifier = modifier.fillMaxSize().padding(paddingValues)) {
            ModerationHeader("COLA DE\nREVISIÓN", onBack) {
                PixelButton(onClick = viewModel::loadReports) {
                    Icon(Icons.Default.Refresh, contentDescription = "Recargar reportes", tint = PixelColors.Edge)
                }
                PixelTextButton("SALIR", signOutViewModel::requestSignOut)
            }
            val contentModifier = Modifier.weight(1f).fillMaxWidth()
            when (val state = uiState) {
                is ModerationReportsUiState.Loading -> PixelLoading(contentModifier)
                is ModerationReportsUiState.AccessDenied ->
                    PixelStateMessage(
                        title = "Acceso restringido",
                        message = "Esta pantalla de moderación es exclusiva para personal autorizado con rol de Moderador.",
                        actionLabel = "Volver",
                        onAction = onBack,
                        modifier = contentModifier,
                    )
                is ModerationReportsUiState.Error ->
                    PixelStateMessage(
                        title = "Sin reportes",
                        message = "No se pudieron cargar los reportes de moderación.",
                        actionLabel = "Reintentar",
                        onAction = viewModel::loadReports,
                        modifier = contentModifier,
                    )
                is ModerationReportsUiState.Success ->
                    LazyColumn(
                        state = listState,
                        modifier = contentModifier,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item { PanicAlertsSection() }
                        item { QueueSummary(state.reports) }
                        item {
                            PixelActionButton(
                                if (showFilters) "OCULTAR FILTROS" else "FILTRAR Y ORDENAR",
                                { showFilters = !showFilters },
                            )
                        }
                        item {
                            if (showFilters) {
                                FilterPanel(state, viewModel)
                            } else {
                                Text(activeFilters(state), style = PixelMetaStyle, color = PixelColors.MutedText)
                            }
                        }
                        if (state.reports.isEmpty()) {
                            item {
                                PixelPanel {
                                    Text("No hay reportes en este criterio.", style = PixelBodyStyle, color = PixelColors.Text)
                                }
                            }
                        } else {
                            items(state.reports, key = { it.id }) { report ->
                                ModerationReportCard(report = report, onClick = { onOpenReport(report) })
                            }
                        }
                    }
            }
        }
    }
}

@Composable
private fun QueueSummary(reports: List<ModerationReport>) {
    PixelStatPair(
        { PixelStatTile(reports.size, "Casos visibles", PixelColors.Text, it) },
        {
            val urgent = reports.count { report -> report.reportPriority == ReportPriority.ALTA }
            PixelStatTile(urgent, "Urgentes", PixelColors.Redstone, it)
        },
    )
}

/** Resumen de lo que se está viendo mientras los filtros están ocultos. */
private fun activeFilters(state: ModerationReportsUiState.Success): String =
    listOf(
        "Estado: ${state.selectedStatus?.label ?: "Todos"}",
        "Prioridad: ${state.selectedPriority?.dbValue ?: "Todas"}",
        "Tipo: ${state.selectedTargetType ?: "Todos"}",
    ).joinToString(" · ")

/** Criterios de ordenamiento y filtrado de la cola. */
@Composable
private fun FilterPanel(
    state: ModerationReportsUiState.Success,
    viewModel: ModerationReportsViewModel,
) {
    PixelPanel {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PixelChoiceGroup(
                label = "Ordenar",
                options = ReportSortOrder.entries.map { it to it.label },
                selected = state.sortOrder,
                onSelect = viewModel::updateSortOrder,
            )
            PixelChoiceGroup(
                label = "Prioridad",
                options = listOf<Pair<ReportPriority?, String>>(null to "Todas") + ReportPriority.entries.map { it to it.dbValue },
                selected = state.selectedPriority,
                onSelect = viewModel::updatePriorityFilter,
            )
            PixelChoiceGroup(
                label = "Estado",
                options = listOf<Pair<ReportStatus?, String>>(null to "Todos") + ReportStatus.entries.map { it to it.label },
                selected = state.selectedStatus,
                onSelect = viewModel::updateStatusFilter,
            )
            PixelChoiceGroup(
                label = "Tipo de contenido",
                options = listOf<Pair<String?, String>>(null to "Todos") + listOf("Misión", "Usuario", "Comentario").map { it to it },
                selected = state.selectedTargetType,
                onSelect = viewModel::updateTargetTypeFilter,
            )
        }
    }
}

/** Tarjeta con los detalles de un reporte; solo misiones y usuarios tienen revisión. */
@Composable
private fun ModerationReportCard(
    report: ModerationReport,
    onClick: () -> Unit,
) {
    val color = priorityColor(report.reportPriority)
    PixelAccentPanel(color) {
        PixelChipRow {
            PixelChip("Prioridad ${report.priority}", color)
            PixelChip(report.targetType, PixelColors.Diamond)
            PixelChip(report.status, PixelColors.Stone)
        }
        Text(report.reason, style = PixelTitleStyle, color = PixelColors.Text)
        report.details?.takeIf(String::isNotBlank)?.let {
            Text(it, style = PixelBodyStyle, color = PixelColors.MutedText)
        }
        Text(
            "Reportó: ${report.reporterProfile?.fullName ?: "Usuario"}\n${formatAppealDate(report.createdAt)}",
            style = PixelMetaStyle,
            color = PixelColors.Stone,
        )
        val canOpen =
            report.targetType.equals("Misión", ignoreCase = true) || report.targetType.equals("Usuario", ignoreCase = true)
        if (canOpen) {
            PixelActionButton("REVISAR", onClick, PixelColors.Gold, PixelColors.OnGold)
        }
    }
}
