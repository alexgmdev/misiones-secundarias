package com.groovycow.misionessecundarias.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.groovycow.misionessecundarias.domain.model.MetricComparison
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import java.text.NumberFormat
import java.time.YearMonth
import java.util.Locale

/** Selección y comparación de los dos períodos mensuales. */
@Composable
internal fun ComparePeriodsDialog(
    state: PeriodComparisonUiState,
    onSelectPeriods: (YearMonth, YearMonth) -> Unit,
    onCompare: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        PixelPanel {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Comparar períodos",
                    style = PixelTitleStyle,
                    color = PixelColors.Text,
                    modifier = Modifier.semantics { heading() },
                )
                ComparisonSelectors(state, onSelectPeriods)
                Text(
                    "Las misiones creadas incluyen borradores.",
                    style = PixelBodyStyle,
                    color = PixelColors.MutedText,
                )
                ComparisonResultContent(state.result)
                if (state.result != PeriodComparisonResult.Loading) {
                    PixelTextButton(
                        text = if (state.result is PeriodComparisonResult.Error) "Reintentar" else "Comparar",
                        onClick = onCompare,
                        modifier = Modifier.fillMaxWidth(),
                        color = PixelColors.Diamond,
                        textColor = PixelColors.OnDiamond,
                    )
                }
                PixelTextButton(text = "Cerrar", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ComparisonSelectors(
    state: PeriodComparisonUiState,
    onSelectPeriods: (YearMonth, YearMonth) -> Unit,
) {
    Text("Período A · base", style = PixelBodyStyle, color = PixelColors.Text)
    MetricsMonthSelector(
        month = state.periodA,
        onPrevious = { onSelectPeriods(state.periodA.minusMonths(1), state.periodB) },
        onNext = { onSelectPeriods(state.periodA.plusMonths(1), state.periodB) },
        periodLabel = "período A",
    )
    Text("Período B", style = PixelBodyStyle, color = PixelColors.Text)
    MetricsMonthSelector(
        month = state.periodB,
        onPrevious = { onSelectPeriods(state.periodA, state.periodB.minusMonths(1)) },
        onNext = { onSelectPeriods(state.periodA, state.periodB.plusMonths(1)) },
        periodLabel = "período B",
    )
    if (state.periodA == state.currentMonth || state.periodB == state.currentMonth) {
        Text("El mes actual muestra datos parciales.", style = PixelBodyStyle, color = PixelColors.Gold)
    }
}

@Composable
private fun ComparisonResultContent(result: PeriodComparisonResult) {
    when (result) {
        PeriodComparisonResult.Idle -> Unit
        PeriodComparisonResult.Loading -> CircularProgressIndicator(color = PixelColors.Diamond)
        is PeriodComparisonResult.Error -> PublicationMetricsMessage(result.error)
        is PeriodComparisonResult.Success -> {
            ComparisonMetric("Misiones creadas", result.comparison.missions)
            ComparisonMetric("Usuarios registrados", result.comparison.users)
        }
    }
}

@Composable
private fun ComparisonMetric(
    label: String,
    metric: MetricComparison,
) {
    val locale = Locale.forLanguageTag("es-CO")
    val counts = remember { NumberFormat.getIntegerInstance(locale) }
    val percentages = remember { NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 2 } }
    val change = metric.percentageChange
    val variation =
        if (change == null) {
            "Variación no calculable"
        } else {
            val formatted = percentages.format(change / 100)
            if (change > 0) "Variación +$formatted" else "Variación $formatted"
        }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = PixelBodyStyle, color = PixelColors.Text, modifier = Modifier.semantics { heading() })
        Text(
            "A ${counts.format(metric.countA)} · B ${counts.format(metric.countB)}",
            style = PixelBodyStyle,
            color = PixelColors.MutedText,
        )
        Text(variation, style = PixelBodyStyle, color = PixelColors.Diamond)
    }
}
