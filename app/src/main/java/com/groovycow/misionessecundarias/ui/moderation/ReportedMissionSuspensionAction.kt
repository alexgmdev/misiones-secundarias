package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ReportedMissionSuspensionAction(
    report: ModerationReport,
    isSuspended: Boolean,
    onSuspended: () -> Unit,
    viewModel: ReportedMissionSuspensionViewModel =
        koinViewModel(key = "suspend-reported-mission-${report.id}") { parametersOf(report) },
) {
    val state by viewModel.uiState.collectAsState()
    var showDialog by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    LaunchedEffect(state.isSuspended) {
        if (state.isSuspended) onSuspended()
    }

    if (isSuspended || state.isSuspended) {
        Text("La misión está suspendida definitivamente.", color = ModerationBrown)
    } else {
        Text("Retira la misión de forma permanente si confirmaste una infracción comunitaria.", color = ModerationBrown)
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { showDialog = true },
            enabled = !state.isSuspending,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9A3028)),
        ) {
            Text("Suspender Misión")
        }
        state.message?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = if (state.hasError) Color(0xFF9A3028) else ModerationForest)
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { if (!state.isSuspending) showDialog = false },
            title = { Text("Suspender misión") },
            text = {
                Column {
                    Text(
                        "La publicación se retirará definitivamente y las postulaciones " +
                            "activas se cancelarán. Esta decisión quedará en la bitácora administrativa.",
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { if (it.length <= 500) reason = it },
                        label = { Text("Motivo de la suspensión") },
                        supportingText = { Text("${reason.length}/500") },
                        minLines = 3,
                        maxLines = 5,
                        enabled = !state.isSuspending,
                    )
                    state.message?.takeIf { state.hasError }?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, color = Color(0xFF9A3028))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.suspend(reason) },
                    enabled = reason.isNotBlank() && !state.isSuspending,
                ) {
                    if (state.isSuspending) {
                        CircularProgressIndicator(Modifier.height(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Confirmar suspensión")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }, enabled = !state.isSuspending) { Text("Cancelar") }
            },
        )
    }
}

private val ModerationForest = Color(0xFF214E34)
private val ModerationBrown = Color(0xFF594A3C)
