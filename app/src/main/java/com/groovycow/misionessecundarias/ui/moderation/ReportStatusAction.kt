package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.ui.components.PixelActionButton
import com.groovycow.misionessecundarias.ui.components.PixelChip
import com.groovycow.misionessecundarias.ui.components.PixelMetaStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ReportStatusAction(
    report: ModerationReport,
    modifier: Modifier = Modifier,
    onStatusUpdated: () -> Unit = {},
    viewModel: ReportStatusActionViewModel = koinViewModel(key = "report-status-${report.id}") { parametersOf(report) },
) {
    val state by viewModel.uiState.collectAsState()
    val reportsViewModel: ModerationReportsViewModel = koinViewModel()

    LaunchedEffect(state.refreshReports) {
        if (state.refreshReports) {
            reportsViewModel.loadReports()
            onStatusUpdated()
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Estado del reporte", style = PixelMetaStyle, color = PixelColors.MutedText, modifier = Modifier.weight(1f))
            PixelChip(state.status.label, if (state.status == ReportStatus.PENDIENTE) PixelColors.Gold else PixelColors.Stone)
        }
        if (state.status == ReportStatus.PENDIENTE) {
            PixelActionButton(
                text = if (state.isUpdating) "ACTUALIZANDO..." else "MARCAR EN REVISIÓN",
                onClick = viewModel::markInReview,
                color = PixelColors.Diamond,
                textColor = PixelColors.OnDiamond,
                enabled = !state.isUpdating,
            )
        }
        state.feedback?.let {
            Text(it, style = PixelMetaStyle, color = if (state.hasError) PixelColors.Redstone else PixelColors.Grass)
        }
    }
}
