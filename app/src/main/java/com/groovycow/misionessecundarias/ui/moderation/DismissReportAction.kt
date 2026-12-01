package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Componente con el botón y diálogo de confirmación para 'Desestimar Reporte' (HU - Moderación y Seguridad).
 */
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
        Text("Este reporte fue desestimado por el equipo de moderación.", color = ModerationBrown)
    } else if (report.reportStatus in setOf(ReportStatus.PENDIENTE, ReportStatus.EN_REVISION)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { showDialog = true },
                enabled = !state.isDismissing,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ModerationForest),
            ) {
                if (state.isDismissing) {
                    CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Desestimar Reporte", fontWeight = FontWeight.Bold)
                }
            }

            state.message?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(it, color = if (state.hasError) ModerationCoral else ModerationForest)
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { if (!state.isDismissing) showDialog = false },
            title = { Text("Desestimar reporte") },
            text = {
                Text(
                    "¿Confirmas que esta denuncia carece de sustento? " +
                        "Se archivará como desestimada sin aplicar ninguna sanción ni afectar al usuario o publicación.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDialog = false
                        viewModel.dismiss()
                    },
                    enabled = !state.isDismissing,
                ) {
                    Text("Confirmar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDialog = false },
                    enabled = !state.isDismissing,
                ) {
                    Text("Cancelar")
                }
            },
        )
    }
}

private val ModerationForest = Color(0xFF214E34)
private val ModerationBrown = Color(0xFF594A3C)
private val ModerationCoral = Color(0xFFE85D3F)
