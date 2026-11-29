package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ReportStatus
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

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Estado del reporte", style = MaterialTheme.typography.labelMedium, color = ReportStatusForest)
            Text(state.status.label, style = MaterialTheme.typography.labelMedium, color = ReportStatusForest)
        }
        if (state.status == ReportStatus.PENDIENTE) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = viewModel::markInReview,
                enabled = !state.isUpdating,
                colors = ButtonDefaults.buttonColors(containerColor = ReportStatusForest),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.isUpdating) {
                    CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (state.isUpdating) "Actualizando…" else "Marcar En Revisión")
            }
        }
        state.feedback?.let {
            Spacer(Modifier.height(6.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.hasError) ReportStatusCoral else ReportStatusForest,
            )
        }
    }
}

private val ReportStatusForest = Color(0xFF214E34)
private val ReportStatusCoral = Color(0xFFE85D3F)
