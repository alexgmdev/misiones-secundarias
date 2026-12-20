package com.groovycow.misionessecundarias.ui.missions.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.MissionApplicant
import com.groovycow.misionessecundarias.domain.model.ParticipantAlert
import com.groovycow.misionessecundarias.domain.model.ProgressSignal
import com.groovycow.misionessecundarias.domain.model.SolverMood
import com.groovycow.misionessecundarias.domain.model.participantAlerts
import org.koin.androidx.compose.koinViewModel

/**
 * Alertas de los participantes en el panel en vivo (HU-061): lista y aviso emergente.
 *
 * No muestra nada hasta tener los participantes de la misión.
 */
@Composable
fun ParticipantAlertsSection(
    missionId: String,
    signals: List<ProgressSignal>?,
    moods: List<SolverMood>?,
    participants: List<MissionApplicant>,
    viewModel: AlertPopupViewModel = koinViewModel(),
) {
    // Al cambiar de misión pueden quedar un instante los participantes de la anterior.
    if (participants.isEmpty() || participants.any { it.missionId != missionId }) return
    val alerts = participantAlerts(signals.orEmpty(), moods.orEmpty(), participants)
    val popup by viewModel.popup.collectAsState()

    // El aviso emergente espera ambas consultas para no anunciar alertas que ya existían.
    if (signals != null && moods != null) {
        LaunchedEffect(missionId, alerts) { viewModel.update(missionId, alerts) }
    }

    AlertList(alerts)
    popup?.let { NewAlertDialog(it, viewModel::dismiss) }
}

@Composable
private fun AlertList(alerts: List<ParticipantAlert>) {
    val hasConcerns = alerts.any { it.isConcern }
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(3.dp, if (hasConcerns) AlertCoral else AlertForest),
        colors = CardDefaults.cardColors(containerColor = Color.White),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = "Alertas de los participantes", color = AlertForest, fontWeight = FontWeight.ExtraBold)
            if (alerts.isEmpty()) {
                Text(text = "Aún no hay alertas.", color = AlertForest)
            }
            alerts.forEach {
                Text(text = it.text, color = alertColor(it), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun NewAlertDialog(
    alert: ParticipantAlert,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva alerta", color = alertColor(alert), fontWeight = FontWeight.ExtraBold) },
        text = { Text(alert.text, fontWeight = FontWeight.Bold) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Entendido") } },
    )
}

private fun alertColor(alert: ParticipantAlert) = if (alert.isConcern) AlertCoral else AlertForest

private val AlertForest = Color(0xFF224D36)
private val AlertCoral = Color(0xFFC94A32)
