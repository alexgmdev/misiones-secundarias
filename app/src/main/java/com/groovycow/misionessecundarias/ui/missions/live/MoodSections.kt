package com.groovycow.misionessecundarias.ui.missions.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.MissionApplicant
import com.groovycow.misionessecundarias.domain.model.MyApplication
import com.groovycow.misionessecundarias.domain.model.SolverMood
import com.groovycow.misionessecundarias.domain.model.dissatisfiedNames
import com.groovycow.misionessecundarias.domain.model.moodPercent
import org.koin.androidx.compose.koinViewModel

/** Muestra el botón de ánimo solo si el usuario fue aceptado y la misión está en curso (HU-057). */
@Composable
fun SolverMoodSlot(application: MyApplication) {
    if (application.status == "Aceptado" && application.mission.status == "En progreso") {
        SolverMoodButton(application.missionId, Modifier.padding(top = 12.dp))
    }
}

/** Botón del solucionador para reportar si está conforme con la misión en curso. */
@Composable
private fun SolverMoodButton(
    missionId: String,
    modifier: Modifier = Modifier,
    viewModel: SolverMoodViewModel = koinViewModel(),
) {
    val states by viewModel.uiState.collectAsState()
    val state = states[missionId] ?: SolverMoodUiState()
    LaunchedEffect(missionId) { viewModel.load(missionId) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val satisfied = state.isSatisfied
        Button(
            onClick = { if (satisfied == null) viewModel.load(missionId) else viewModel.toggle(missionId) },
            enabled = !state.isBusy,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = if (satisfied == false) MoodCoral else MoodForest),
        ) {
            Text(
                text =
                    when (satisfied) {
                        true -> "Me siento bien · toca si no estás conforme"
                        false -> "No estoy conforme · toca si ya estás bien"
                        null -> "Cargar mi estado de ánimo"
                    },
                fontWeight = FontWeight.Bold,
            )
        }
        state.error?.let { Text(text = it, color = MoodCoral, fontWeight = FontWeight.Bold) }
    }
}

/**
 * Ánimo del grupo en el panel en vivo: barra de porcentaje (HU-052) y alerta de disconformes (HU-057).
 *
 * No muestra nada sin participantes ni mientras [moods] sea null.
 */
@Composable
fun MoodSection(
    moods: List<SolverMood>?,
    participants: List<MissionApplicant>,
) {
    val percent = moods?.let { moodPercent(it, participants) } ?: return
    MoodBar(percent, Modifier.padding(top = 16.dp))
    val names = dissatisfiedNames(moods, participants)
    if (names.isNotEmpty()) {
        MoodAlerts(names, Modifier.padding(top = 16.dp))
    }
}

@Composable
private fun MoodBar(
    percent: Int,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(3.dp, MoodForest),
        colors = CardDefaults.cardColors(containerColor = Color.White),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = "Ánimo del grupo: $percent%", color = MoodForest, fontWeight = FontWeight.ExtraBold)
            LinearProgressIndicator(
                progress = { percent / PERCENT_BASE },
                modifier = Modifier.fillMaxWidth().height(12.dp),
                color = MoodForest,
                trackColor = MoodTrack,
            )
        }
    }
}

@Composable
private fun MoodAlerts(
    names: List<String>,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(3.dp, MoodCoral),
        colors = CardDefaults.cardColors(containerColor = Color.White),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = "Alerta de ánimo", color = MoodCoral, fontWeight = FontWeight.ExtraBold)
            names.forEach { name ->
                Text(text = "$name no está conforme", color = MoodForest, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private val MoodForest = Color(0xFF224D36)
private val MoodCoral = Color(0xFFC94A32)
private val MoodTrack = Color(0xFFDCEFD3)
private const val PERCENT_BASE = 100f
