package com.groovycow.misionessecundarias.ui.missions.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.MissionApplicant
import com.groovycow.misionessecundarias.domain.model.MyApplication
import com.groovycow.misionessecundarias.domain.model.ProgressSignal
import com.groovycow.misionessecundarias.domain.model.ProgressSignalKind
import com.groovycow.misionessecundarias.domain.model.progressMessages
import org.koin.androidx.compose.koinViewModel

/** Acciones del solucionador mientras participa en una misión en curso (HU-057 y HU-058). */
@Composable
fun SolverLiveActions(application: MyApplication) {
    if (application.status == "Aceptado" && application.mission.status == "En progreso") {
        Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SolverMoodButton(application.missionId)
            ProgressSignalButton(application.missionId)
        }
    }
}

@Composable
private fun ProgressSignalButton(
    missionId: String,
    viewModel: SendSignalViewModel = koinViewModel(),
) {
    val states by viewModel.uiState.collectAsState()
    val state = states[missionId] ?: SendSignalUiState()

    OutlinedButton(
        onClick = { viewModel.send(missionId, ProgressSignalKind.POSITIVE) },
        enabled = !state.isSending,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(2.dp, SignalForest),
    ) {
        Text(text = "Hubo un avance (+%)", color = SignalForest, fontWeight = FontWeight.Bold)
    }
    state.message?.let {
        Text(text = it, color = if (state.isError) SignalCoral else SignalForest, fontWeight = FontWeight.Bold)
    }
}

/** Avisos de progreso recibidos por el publicador; no muestra nada si no hay señales. */
@Composable
fun ProgressSignalsSection(
    signals: List<ProgressSignal>,
    participants: List<MissionApplicant>,
) {
    val messages = progressMessages(signals, participants)
    if (messages.isEmpty()) return
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(3.dp, SignalForest),
        colors = CardDefaults.cardColors(containerColor = Color.White),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = "Avisos de progreso", color = SignalForest, fontWeight = FontWeight.ExtraBold)
            messages.forEach { Text(text = it, color = SignalForest, fontWeight = FontWeight.Bold) }
        }
    }
}

private val SignalForest = Color(0xFF224D36)
private val SignalCoral = Color(0xFFC94A32)
