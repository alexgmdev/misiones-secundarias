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

/**
 * Acción "Desactivar cuenta" del moderador sobre un reporte de usuario (HU-012): diálogo con motivo obligatorio, sin contraseña.
 *
 * @param report Reporte de usuario en revisión.
 * @param nickname Apodo del usuario reportado, para el título del diálogo.
 * @param onDeactivated Se invoca cuando la cuenta quedó desactivada.
 */
@Composable
fun ModeratorDeactivateAccountAction(
    report: ModerationReport,
    nickname: String,
    onDeactivated: () -> Unit,
    viewModel: ModeratorDeactivateAccountViewModel =
        koinViewModel(key = "deactivate-reported-user-${report.id}") { parametersOf(report) },
) {
    val state by viewModel.uiState.collectAsState()
    var showDialog by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    LaunchedEffect(state.isDeactivated) {
        if (state.isDeactivated) {
            showDialog = false
            onDeactivated()
        }
    }

    if (state.isDeactivated) {
        Text(state.message.orEmpty(), color = DeactivateGreen)
        return
    }
    Text("Desactiva y anonimiza la cuenta si la falta es irreparable.", color = DeactivateBrown)
    Spacer(Modifier.height(10.dp))
    Button(
        onClick = { showDialog = true },
        enabled = !state.isDeactivating,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = DeactivateRed),
    ) { Text("Desactivar cuenta") }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { if (!state.isDeactivating) showDialog = false },
            title = { Text("¿Desactivar la cuenta de $nickname?") },
            text = {
                Column {
                    Text("La cuenta se anonimizará y no podrá volver a ingresar. El reporte quedará resuelto.")
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { if (it.length <= 500) reason = it },
                        label = { Text("Motivo") },
                        supportingText = { Text("${reason.length}/500") },
                        minLines = 3,
                        maxLines = 5,
                        enabled = !state.isDeactivating,
                    )
                    state.message?.takeIf { state.hasError }?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, color = DeactivateRed)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.deactivate(reason) }, enabled = !state.isDeactivating) {
                    if (state.isDeactivating) {
                        CircularProgressIndicator(Modifier.height(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Desactivar")
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }, enabled = !state.isDeactivating) { Text("Cancelar") } },
        )
    }
}

private val DeactivateGreen = Color(0xFF214E34)
private val DeactivateBrown = Color(0xFF594A3C)
private val DeactivateRed = Color(0xFF9A3028)
