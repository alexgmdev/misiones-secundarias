package com.groovycow.misionessecundarias.ui.missions.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.MyApplication
import com.groovycow.misionessecundarias.domain.model.ProgressSignalKind
import com.groovycow.misionessecundarias.ui.safety.PanicButton
import org.koin.androidx.compose.koinViewModel

/** Acciones del solucionador mientras participa en una misión en curso (HU-057, HU-058, HU-059, HU-063 y HU-074). */
@Composable
fun SolverLiveActions(
    application: MyApplication,
    onLeftMission: (String) -> Unit = {},
) {
    if (application.status != "Aceptado") return
    if (application.mission.status == "Cancelada") {
        // Sin este aviso, tras una rendición aprobada los botones desaparecerían sin explicación (HU-063).
        Text(
            text = "Misión cancelada",
            modifier = Modifier.padding(top = 12.dp),
            color = SignalCoral,
            fontWeight = FontWeight.ExtraBold,
        )
    }
    if (application.mission.status == "En progreso") {
        Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SolverMoodButton(application.missionId)
            ProgressSignalButtons(application.missionId)
            SurrenderVoteSection(application.missionId)
            AbandonMissionSection(application, onLeftMission)
            PanicButton(application.missionId, Modifier.align(Alignment.End))
        }
    }
}

@Composable
private fun ProgressSignalButtons(
    missionId: String,
    viewModel: SendSignalViewModel = koinViewModel(),
) {
    val states by viewModel.uiState.collectAsState()
    val state = states[missionId] ?: SendSignalUiState()

    SignalButton("Hubo un avance (+%)", SignalForest, !state.isSending) {
        viewModel.send(missionId, ProgressSignalKind.POSITIVE)
    }
    SignalButton("Hubo un contratiempo (-%)", SignalCoral, !state.isSending) {
        viewModel.send(missionId, ProgressSignalKind.NEGATIVE)
    }
    state.message?.let {
        Text(text = it, color = if (state.isError) SignalCoral else SignalForest, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SignalButton(
    label: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(2.dp, color),
    ) {
        Text(text = label, color = color, fontWeight = FontWeight.Bold)
    }
}

private val SignalForest = Color(0xFF224D36)
private val SignalCoral = Color(0xFFC94A32)
