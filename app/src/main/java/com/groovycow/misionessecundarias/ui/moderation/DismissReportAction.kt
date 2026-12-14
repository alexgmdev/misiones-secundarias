package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.ui.components.PixelActionButton
import com.groovycow.misionessecundarias.ui.components.PixelMetaStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelDialog
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun DismissReportAction(
    report: ModerationReport,
    onDismissed: () -> Unit = {},
    viewModel: DismissReportViewModel =
        koinViewModel(key = "dismiss-report-${report.id}") { parametersOf(report) },
) {
    val state by viewModel.uiState.collectAsState()
    var showDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.isDismissed) {
        if (state.isDismissed) onDismissed()
    }

    if (report.reportStatus == ReportStatus.DESESTIMADO || state.isDismissed) {
        Text(
            "Este reporte fue desestimado por el equipo de moderación.",
            style = PixelMetaStyle,
            color = PixelColors.MutedText,
        )
    } else if (report.reportStatus in setOf(ReportStatus.PENDIENTE, ReportStatus.EN_REVISION)) {
        PixelActionButton(
            text = if (state.isDismissing) "DESESTIMANDO..." else "DESESTIMAR REPORTE",
            onClick = { showDialog = true },
            enabled = !state.isDismissing,
        )
        state.message?.let {
            Text(it, style = PixelMetaStyle, color = if (state.hasError) PixelColors.Redstone else PixelColors.Grass)
        }
    }

    if (showDialog) {
        PixelDialog(
            title = "¿DESESTIMAR EL REPORTE?",
            titleColor = PixelColors.Gold,
            message = "Se archivará como desestimado, sin aplicar sanciones ni afectar al usuario o la publicación.",
            onDismiss = { if (!state.isDismissing) showDialog = false },
        ) {
            PixelActionButton(
                text = "CONFIRMAR",
                onClick = {
                    showDialog = false
                    viewModel.dismiss()
                },
                color = PixelColors.Gold,
                textColor = PixelColors.OnGold,
                enabled = !state.isDismissing,
            )
            PixelActionButton("CANCELAR", { showDialog = false }, enabled = !state.isDismissing)
        }
    }
}
