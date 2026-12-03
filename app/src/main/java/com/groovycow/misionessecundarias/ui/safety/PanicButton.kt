package com.groovycow.misionessecundarias.ui.safety

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import com.groovycow.misionessecundarias.ui.theme.NaturePalette.AlertCoral
import org.koin.androidx.compose.koinViewModel

/**
 * Botón flotante "Pánico" con confirmación de un toque y reintento (HU-073).
 *
 * Mostrarlo solo mientras la misión está `En progreso`. Antes de enviar pide el permiso de ubicación si falta, pero
 * nunca bloquea: si se niega, la alerta se envía sin coordenadas.
 *
 * @param missionId Misión en la que se activa la alerta.
 */
@Composable
fun PanicButton(
    missionId: String,
    modifier: Modifier = Modifier,
    viewModel: PanicViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.confirm() }

    ExtendedFloatingActionButton(
        onClick = { viewModel.request(missionId) },
        modifier = modifier,
        containerColor = AlertCoral,
        contentColor = Color.White,
        icon = { Icon(Icons.Filled.Warning, contentDescription = null) },
        text = { Text("Pánico", fontWeight = FontWeight.ExtraBold) },
    )

    if (state.showConfirm || state.isSending) {
        AlertDialog(
            onDismissRequest = viewModel::dismiss,
            title = { Text(PANIC_CONFIRM_TITLE) },
            text = { Text(PANIC_CONFIRM_MESSAGE) },
            confirmButton = {
                TextButton(
                    enabled = !state.isSending,
                    onClick = {
                        val granted =
                            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                                PackageManager.PERMISSION_GRANTED
                        if (granted) viewModel.confirm() else permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    },
                ) {
                    Text(if (state.isSending) "Enviando…" else "Enviar alerta", color = AlertCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::dismiss, enabled = !state.isSending) { Text("Cancelar") } },
        )
    }

    state.message?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissMessage,
            title = { Text(if (state.isError) "No se pudo enviar" else "Alerta de emergencia") },
            text = { Text(message) },
            confirmButton = {
                if (state.canRetry) {
                    TextButton(onClick = viewModel::retry) { Text("Reintentar", color = AlertCoral, fontWeight = FontWeight.Bold) }
                } else {
                    TextButton(onClick = viewModel::dismissMessage) { Text("Aceptar") }
                }
            },
            dismissButton = if (state.canRetry) ({ TextButton(onClick = viewModel::dismissMessage) { Text("Cerrar") } }) else null,
        )
    }
}
