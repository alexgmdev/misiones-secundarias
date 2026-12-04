package com.groovycow.misionessecundarias.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.domain.model.ReportReason
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import com.groovycow.misionessecundarias.ui.theme.pixelBlock

internal val ReportPink = Color(0xFFFF9A8C)
private val ErrorBackground = Color(0xFF3A1512)
private val SmallStyle = TextStyle(fontFamily = PixelBodyStyle.fontFamily, fontSize = 7.sp, lineHeight = 12.sp)

/** Fila radio pixel de un motivo; muestra "PRIORIDAD" si el motivo es urgente. */
@Composable
internal fun ReasonRow(
    reason: ReportReason,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(if (selected) PixelColors.Slot else PixelColors.Night)
                .border(4.dp, PixelColors.Edge)
                .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(22.dp)
                    .background(if (selected) PixelColors.Redstone else PixelColors.Edge)
                    .border(3.dp, PixelColors.Edge),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Text("✓", style = SmallStyle.copy(fontSize = 10.sp), color = PixelColors.OnRedstone)
        }
        Text(reason.label, style = PixelBodyStyle.copy(fontSize = 9.sp), color = PixelColors.Text, modifier = Modifier.weight(1f))
        if (reason.isHighPriority) Text("PRIORIDAD", style = SmallStyle, color = ReportPink)
    }
}

/** Caja de error con borde Redstone. */
@Composable
internal fun ReportErrorBox(message: String) {
    Text(
        text = message,
        style = PixelBodyStyle,
        color = ReportPink,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(ErrorBackground)
                .border(4.dp, PixelColors.Redstone)
                .padding(10.dp),
    )
}

/** Botón "ENVIAR REPORTE": Redstone activo o, si [enabled] es falso, apagado estilo Slot sin acción. */
@Composable
internal fun SendReportButton(
    enabled: Boolean,
    isSubmitting: Boolean,
    onClick: () -> Unit,
) {
    if (enabled) {
        PixelTextButton(
            text = "ENVIAR REPORTE",
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            color = PixelColors.Redstone,
            textColor = PixelColors.OnRedstone,
        )
    } else {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 5.dp)
                    .pixelBlock(PixelColors.Slot)
                    .semantics { disabled() }
                    .height(48.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 3.dp, color = PixelColors.MutedText)
            } else {
                Text("ENVIAR REPORTE", style = PixelTitleStyle, color = PixelColors.Stone, textAlign = TextAlign.Center)
            }
        }
    }
}
