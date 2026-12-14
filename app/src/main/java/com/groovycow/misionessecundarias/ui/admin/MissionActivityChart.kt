package com.groovycow.misionessecundarias.ui.admin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.MissionActivityDay
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Gráfico de barras dobles por día para el mes elegido por el moderador. */
@Composable
internal fun MissionActivityChart(
    state: MissionActivityUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onRetry: () -> Unit,
) {
    PixelPanel {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Creadas y completadas",
                style = PixelTitleStyle,
                color = PixelColors.Text,
                modifier = Modifier.semantics { heading() },
            )
            MetricsMonthSelector(state.month, onPreviousMonth, onNextMonth)
            when (state) {
                is MissionActivityUiState.Loading -> CircularProgressIndicator(color = PixelColors.Diamond)
                is MissionActivityUiState.Error -> ActivityChartError(state.error, onRetry)
                is MissionActivityUiState.Success -> key(state.month) { DailyActivityBars(state.days) }
            }
            Text(
                "Los cierres sin fecha registrada no se incluyen.",
                style = PixelBodyStyle,
                color = PixelColors.MutedText,
            )
        }
    }
}

@Composable
internal fun MetricsMonthSelector(
    month: YearMonth,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    periodLabel: String? = null,
) {
    val suffix = periodLabel?.let { " del $it" }.orEmpty()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Mes anterior$suffix", tint = PixelColors.Edge)
        }
        Text(
            text = month.format(ActivityMonthFormat),
            modifier = Modifier.weight(1f),
            style = PixelBodyStyle,
            color = PixelColors.Text,
            textAlign = TextAlign.Center,
        )
        PixelButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Mes siguiente$suffix", tint = PixelColors.Edge)
        }
    }
}

@Composable
private fun DailyActivityBars(days: List<MissionActivityDay>) {
    val peak = days.maxOf { maxOf(it.created, it.completed) }
    if (peak == 0L) {
        Text("Sin misiones creadas ni completadas en este mes.", style = PixelBodyStyle, color = PixelColors.MutedText)
        return
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Creadas", style = PixelBodyStyle, color = PixelColors.Diamond)
        Text("Completadas", style = PixelBodyStyle, color = PixelColors.Grass)
    }
    Text("Escala 0 a $peak", style = PixelBodyStyle, color = PixelColors.MutedText)
    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
        days.forEach { day -> DayBars(day, peak) }
    }
}

@Composable
private fun DayBars(
    day: MissionActivityDay,
    peak: Long,
) {
    val label = "Día ${day.date.dayOfMonth}: ${day.created} creadas, ${day.completed} completadas"
    Column(
        modifier =
            Modifier.width(42.dp).semantics(mergeDescendants = true) {
                contentDescription = label
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
            drawLine(PixelColors.Slot, Offset(0f, size.height), Offset(size.width, size.height))
            val barWidth = size.width / 4f

            fun drawBar(
                count: Long,
                left: Float,
                color: Color,
            ) {
                val height = (count.toDouble() / peak).toFloat() * size.height
                drawRect(color, Offset(left, size.height - height), Size(barWidth, height))
            }
            drawBar(day.created, barWidth / 2f, PixelColors.Diamond)
            drawBar(day.completed, barWidth * 2f, PixelColors.Grass)
        }
        Text(day.date.dayOfMonth.toString(), style = PixelBodyStyle, color = PixelColors.MutedText)
    }
}

@Composable
private fun ActivityChartError(
    error: AdminError,
    onRetry: () -> Unit,
) {
    val message =
        when (error) {
            AdminError.AccessDenied -> "Solo los moderadores pueden consultar este gráfico."
            AdminError.SessionRequired -> "Inicia sesión para consultar este gráfico."
            AdminError.NoConnection -> "Comprueba tu conexión e inténtalo de nuevo."
            AdminError.ServerError -> "No pudimos cargar este gráfico."
        }
    Text(message, style = PixelBodyStyle, color = PixelColors.MutedText)
    if (error == AdminError.NoConnection || error == AdminError.ServerError) {
        PixelTextButton(text = "Reintentar", onClick = onRetry)
    }
}

private val ActivityMonthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("es-CO"))
