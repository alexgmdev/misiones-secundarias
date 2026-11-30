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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.SurrenderRequest
import com.groovycow.misionessecundarias.domain.model.SurrenderStatus
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel

private const val VOTE_REFRESH_MILLIS = 10_000L

/** Votación de rendición del solucionador (HU-063): ventana emergente y estado de la solicitud. */
@Composable
internal fun SurrenderVoteSection(
    missionId: String,
    viewModel: SurrenderVoteViewModel = koinViewModel(),
) {
    val states by viewModel.uiState.collectAsState()
    val state = states[missionId] ?: SurrenderVoteUiState()
    LaunchedEffect(missionId) {
        while (true) {
            viewModel.load(missionId)
            delay(VOTE_REFRESH_MILLIS)
        }
    }

    val request = state.request ?: return
    if (request.canVote) {
        OutlinedButton(
            onClick = { viewModel.reopen(missionId) },
            enabled = !state.isSending,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(2.dp, VoteCoral),
        ) {
            Text(text = "Votar la rendición", color = VoteCoral, fontWeight = FontWeight.Bold)
        }
    } else {
        Text(text = resultMessage(request), color = VoteCoral, fontWeight = FontWeight.Bold)
    }
    state.error?.let { Text(text = it, color = VoteCoral, fontWeight = FontWeight.Bold) }

    if (state.showsPopup) {
        VoteDialog(
            isSending = state.isSending,
            onVote = { viewModel.vote(missionId, it) },
            onPostpone = { viewModel.postpone(missionId) },
        )
    }
}

@Composable
private fun VoteDialog(
    isSending: Boolean,
    onVote: (Boolean) -> Unit,
    onPostpone: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onPostpone,
        title = { Text("Solicitud de rendición", color = VoteCoral, fontWeight = FontWeight.ExtraBold) },
        text = {
            Text(
                "El publicador pide terminar la misión antes de completarla. " +
                    "Si el 70% acepta, la misión quedará cancelada. Solo puedes votar una vez.",
            )
        },
        confirmButton = {
            TextButton(onClick = { onVote(true) }, enabled = !isSending) {
                Text("Aceptar Rendición", color = VoteCoral, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = { onVote(false) }, enabled = !isSending) {
                Text("Rechazar", color = VoteForest, fontWeight = FontWeight.Bold)
            }
        },
    )
}

private fun resultMessage(request: SurrenderRequest): String =
    when (request.status) {
        SurrenderStatus.APPROVED -> "Rendición aprobada: la misión quedó cancelada."
        SurrenderStatus.REJECTED -> "Rendición rechazada: la misión continúa."
        SurrenderStatus.OPEN ->
            if (request.myVote == true) {
                "Aceptaste la rendición. Esperando los demás votos."
            } else {
                "Rechazaste la rendición. Esperando los demás votos."
            }
    }

private val VoteForest = Color(0xFF224D36)
private val VoteCoral = Color(0xFFC94A32)
