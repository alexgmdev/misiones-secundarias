package com.groovycow.misionessecundarias.ui.moderation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.PanicAlert
import com.groovycow.misionessecundarias.ui.theme.NaturePalette.AlertCoral
import org.koin.androidx.compose.koinViewModel

/** Sección destacada "Alertas de emergencia" de la cola de moderación; no ocupa espacio si no hay alertas (HU-073). */
@Composable
fun PanicAlertsSection(viewModel: PanicAlertsViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(viewModel) { viewModel.load() }
    if (!state.isVisible) return

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = "Alertas de emergencia", color = AlertCoral, fontWeight = FontWeight.ExtraBold)
        state.alerts.forEach { PanicAlertCard(it) }
    }
}

@Composable
private fun PanicAlertCard(alert: PanicAlert) {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(2.dp, AlertCoral),
        colors = CardDefaults.cardColors(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = alert.userName, fontWeight = FontWeight.Bold)
            Text(text = "Misión: ${alert.missionTitle}")
            Text(text = "Hora: ${alert.createdAt.replace('T', ' ').substringBefore('.').removeSuffix("Z")} UTC")
            Text(text = alert.coordinatesLabel)
            if (alert.hasLocation) {
                TextButton(onClick = { openMap(context, alert) }) { Text("Ver en mapa", color = AlertCoral) }
            }
        }
    }
}

private fun openMap(
    context: Context,
    alert: PanicAlert,
) {
    val label = Uri.encode("Alerta de ${alert.userName}")
    val uri = Uri.parse("geo:${alert.latitude},${alert.longitude}?q=${alert.latitude},${alert.longitude}($label)")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        // Sin aplicación de mapas: las coordenadas siguen visibles en la tarjeta.
    }
}
