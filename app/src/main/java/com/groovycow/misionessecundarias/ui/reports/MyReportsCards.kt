package com.groovycow.misionessecundarias.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.domain.model.MyReport
import com.groovycow.misionessecundarias.domain.model.PublicReportStatus
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel

private val SmallStyle = PixelBodyStyle.copy(fontSize = 8.sp, lineHeight = 14.sp)
private val ChipStyle = TextStyle(fontFamily = PixelBodyStyle.fontFamily, fontSize = 7.sp, lineHeight = 10.sp)

/** Color del estado: Diamond (recibido), Gold (en revisión) y Grass (resuelto). */
internal fun statusColor(status: PublicReportStatus): Color =
    when (status) {
        PublicReportStatus.RECEIVED -> PixelColors.Diamond
        PublicReportStatus.IN_REVIEW -> PixelColors.Gold
        PublicReportStatus.RESOLVED -> PixelColors.Grass
    }

private fun onStatusColor(status: PublicReportStatus): Color =
    when (status) {
        PublicReportStatus.RECEIVED -> PixelColors.OnDiamond
        PublicReportStatus.IN_REVIEW -> PixelColors.OnGold
        PublicReportStatus.RESOLVED -> PixelColors.OnGrass
    }

/** Caja "Cómo avanza un reporte" con los tres pasos en bloques de color. */
@Composable
internal fun ReportStepsLegend(modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(PixelColors.Edge)
                .border(3.dp, PixelColors.Slot)
                .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("CÓMO AVANZA UN REPORTE", style = SmallStyle, color = PixelColors.MutedText)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PublicReportStatus.entries.forEach { status ->
                val step = reportStep(status)
                val name = if (status == PublicReportStatus.IN_REVIEW) "EN REVISIÓN" else status.label.uppercase()
                Text(
                    text = "$step $name",
                    style = ChipStyle,
                    color = onStatusColor(status),
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .weight(1f)
                            .background(statusColor(status))
                            .border(3.dp, PixelColors.Edge)
                            .padding(horizontal = 2.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** Tarjeta pixel de un reporte con su chip de estado y barra de progreso. */
@Composable
internal fun ReportCard(
    report: MyReport,
    date: String,
) {
    val color = statusColor(report.publicStatus)
    PixelPanel {
        Box(Modifier.fillMaxWidth().height(4.dp).background(color))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                Text(
                    text = "${report.targetType}: «${report.targetLabel}»",
                    style = PixelBodyStyle,
                    color = PixelColors.Text,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = reportChipLabel(report.publicStatus),
                    style = ChipStyle,
                    color = onStatusColor(report.publicStatus),
                    modifier =
                        Modifier
                            .background(color)
                            .border(3.dp, PixelColors.Edge)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
            Text("Motivo: ${report.reason}", style = SmallStyle, color = PixelColors.MutedText)
            Text("Enviado el $date", style = SmallStyle, color = PixelColors.MutedText)
            ProgressBar(step = reportStep(report.publicStatus), color = color)
        }
    }
}

@Composable
private fun ProgressBar(
    step: Int,
    color: Color,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Paso $step de $REPORT_STEPS" }
                .background(PixelColors.Edge)
                .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(REPORT_STEPS) { index ->
            Box(
                Modifier
                    .weight(1f)
                    .height(8.dp)
                    .background(if (index < step) color else PixelColors.Slot),
            )
        }
    }
}
