package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ReportedMissionVisibilityAction(
    report: ModerationReport,
    isHidden: Boolean,
    viewModel: ReportedMissionVisibilityViewModel =
        koinViewModel(key = "mission-visibility-${report.id}") { parametersOf(report, isHidden) },
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(isHidden) { viewModel.syncVisibility(isHidden) }

    val canHide = report.reportStatus == ReportStatus.PENDIENTE || report.reportStatus == ReportStatus.EN_REVISION
    if (!state.isHidden && !canHide) return

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            if (state.isHidden) {
                "La misión está oculta del público hasta que el equipo restaure su visibilidad."
            } else {
                "Retira temporalmente esta misión de las listas y búsquedas públicas."
            },
            style = MaterialTheme.typography.bodySmall,
            color = VisibilityForest,
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { viewModel.setHidden(!state.isHidden) },
            enabled = !state.isUpdating,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = if (state.isHidden) VisibilityForest else VisibilityCoral),
        ) {
            if (state.isUpdating) {
                CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp, color = Color.White)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                when {
                    state.isUpdating -> "Actualizando…"
                    state.isHidden -> "Restaurar visibilidad"
                    else -> "Ocultar Temporalmente"
                },
            )
        }
        state.message?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = if (state.hasError) VisibilityCoral else VisibilityForest)
        }
    }
}

private val VisibilityForest = Color(0xFF214E34)
private val VisibilityCoral = Color(0xFFE85D3F)
