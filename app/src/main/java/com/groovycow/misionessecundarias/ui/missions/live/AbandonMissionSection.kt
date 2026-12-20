package com.groovycow.misionessecundarias.ui.missions.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.MyApplication
import com.groovycow.misionessecundarias.ui.theme.NaturePalette.AlertCoral
import org.koin.androidx.compose.koinViewModel

/**
 * Botón "Abandonar misión" con diálogo de advertencia (HU-074).
 *
 * @param application Postulación `Aceptado` de una misión `En progreso`.
 * @param onLeftMission Se invoca con el aviso a mostrar cuando el abandono se confirmó en el servidor.
 */
@Composable
internal fun AbandonMissionSection(
    application: MyApplication,
    onLeftMission: (String) -> Unit,
    viewModel: AbandonMissionViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AbandonMissionEvent.Left -> onLeftMission(event.message)
            }
        }
    }

    OutlinedButton(
        onClick = { viewModel.request(application.id) },
        enabled = !state.isAbandoning,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(2.dp, AlertCoral),
    ) {
        Text(text = "Abandonar misión", color = AlertCoral, fontWeight = FontWeight.Bold)
    }
    state.error?.let {
        Text(text = it, color = AlertCoral, fontWeight = FontWeight.Bold)
    }

    if (state.pendingApplicationId == application.id) {
        AlertDialog(
            onDismissRequest = viewModel::dismiss,
            title = { Text("¿Abandonar la misión?") },
            text = {
                Text(
                    "Dejarás de participar en «${application.mission.title}». " +
                        "El publicador será notificado y no podrás volver a unirte.",
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirm, enabled = !state.isAbandoning) {
                    Text("Abandonar", color = AlertCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismiss, enabled = !state.isAbandoning) { Text("Cancelar") }
            },
        )
    }
}
