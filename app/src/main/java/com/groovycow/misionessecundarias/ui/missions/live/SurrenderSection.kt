package com.groovycow.misionessecundarias.ui.missions.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.SURRENDER_APPROVAL_PERCENT
import com.groovycow.misionessecundarias.domain.model.SurrenderStatus
import com.groovycow.misionessecundarias.domain.model.requiredApprovals

private const val FULL_PROGRESS = 100

/**
 * Rendición anticipada en el panel en vivo (HU-062): botón para solicitarla y estado de la votación.
 *
 * El botón no se ofrece sin solucionadores ni cuando la misión ya llegó al 100%. Muestra los votos (HU-063).
 */
@Composable
fun SurrenderSection(
    state: SurrenderUiState,
    progressPercent: Int,
    solvers: Int,
    onRequest: () -> Unit,
) {
    val status = state.request?.status
    val canRequest = solvers > 0 && progressPercent < FULL_PROGRESS
    if (!state.isLoaded || (status == null && !canRequest)) return
    val needed = "Se requieren ${requiredApprovals(solvers)} de $solvers aprobaciones ($SURRENDER_APPROVAL_PERCENT%)."

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.request?.let { request ->
            val tally = "A favor: ${request.approvals} · En contra: ${request.rejections}"
            when (request.status) {
                SurrenderStatus.OPEN -> SurrenderNotice("Votación de rendición abierta", "$needed\n$tally")
                SurrenderStatus.APPROVED -> SurrenderNotice("Rendición aprobada", "La misión quedó cancelada.\n$tally")
                SurrenderStatus.REJECTED -> SurrenderNotice("Rendición rechazada", "La misión continúa.\n$tally")
            }
        }
        if (canRequest && (status == null || status == SurrenderStatus.REJECTED)) {
            SurrenderButton(needed, !state.isSending, onRequest)
        }
        state.error?.let { Text(text = it, color = SurrenderCoral, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun SurrenderButton(
    needed: String,
    enabled: Boolean,
    onRequest: () -> Unit,
) {
    var isConfirming by remember { mutableStateOf(false) }

    OutlinedButton(
        onClick = { isConfirming = true },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, SurrenderCoral),
    ) {
        Text(text = "Finalizar / Rendición", color = SurrenderCoral, fontWeight = FontWeight.ExtraBold)
    }

    if (isConfirming) {
        AlertDialog(
            onDismissRequest = { isConfirming = false },
            title = { Text("¿Solicitar la rendición?", fontWeight = FontWeight.ExtraBold) },
            text = { Text("Los solucionadores votarán si la misión termina antes de completarse. $needed") },
            confirmButton = {
                TextButton(
                    onClick = {
                        isConfirming = false
                        onRequest()
                    },
                ) {
                    Text("Solicitar", color = SurrenderCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { isConfirming = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SurrenderNotice(
    title: String,
    detail: String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(3.dp, SurrenderCoral),
        colors = CardDefaults.cardColors(containerColor = Color.White),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = title, color = SurrenderCoral, fontWeight = FontWeight.ExtraBold)
            Text(text = detail, color = SurrenderForest, fontWeight = FontWeight.Bold)
        }
    }
}

private val SurrenderForest = Color(0xFF224D36)
private val SurrenderCoral = Color(0xFFC94A32)
