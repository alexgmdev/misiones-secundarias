package com.groovycow.misionessecundarias.ui.moderation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.domain.model.PanicAlert
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import com.groovycow.misionessecundarias.ui.theme.pixelBlock
import org.koin.androidx.compose.koinViewModel

/** Sección destacada "Alertas de emergencia" de la cola de moderación; no ocupa espacio si no hay alertas (HU-073). */
@Composable
fun PanicAlertsSection(viewModel: PanicAlertsViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(viewModel) { viewModel.load() }
    if (!state.isVisible) return

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(12.dp).background(PixelColors.Redstone))
            Text(
                text = "ALERTAS DE EMERGENCIA · ${state.alerts.size}",
                style = PixelTitleStyle.copy(fontSize = 9.sp),
                color = AlertPink,
            )
        }
        state.alerts.forEach { PanicAlertCard(it) }
    }
}

@Composable
private fun PanicAlertCard(alert: PanicAlert) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp).pixelBlock(AlertCardBackground, highlight = 0.08f)) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(PixelColors.Redstone))
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("ALERTA DE ${alert.userName}", style = PixelTitleStyle.copy(fontSize = 10.sp), color = AlertPink)
            Text("Misión: ${alert.missionTitle}", style = AlertBodyStyle, color = AlertDetail)
            Text(
                "Hora: ${alert.createdAt.replace('T', ' ').substringBefore('.').removeSuffix("Z")} UTC",
                style = AlertBodyStyle,
                color = AlertDetail,
            )
            Text(alert.coordinatesLabel, style = AlertBodyStyle, color = AlertDetail)
            if (alert.hasLocation) {
                PixelTextButton(
                    text = "VER EN MAPA",
                    onClick = { openMap(context, alert) },
                    modifier = Modifier.fillMaxWidth(),
                    color = PixelColors.Redstone,
                    textColor = PixelColors.OnRedstone,
                )
            }
        }
    }
}

private val AlertPink = Color(0xFFFF9A8C)
private val AlertDetail = Color(0xFFF3D6D0)
private val AlertCardBackground = Color(0xFF2A1420)
private val AlertBodyStyle = PixelBodyStyle.copy(fontSize = 8.sp)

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
