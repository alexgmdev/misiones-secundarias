package com.groovycow.misionessecundarias.ui.admin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.MissionCategoryShare
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import java.text.NumberFormat
import java.util.Locale

/** Presenta las categorías ordenadas con barras respecto al total global. */
@Composable
internal fun MissionCategoryChart(
    state: MissionCategoryUiState,
    onRetry: () -> Unit,
) {
    PixelPanel {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Misiones por categoría",
                style = PixelTitleStyle,
                color = PixelColors.Text,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Incluye todas las misiones y los borradores.",
                style = PixelBodyStyle,
                color = PixelColors.MutedText,
            )
            when (state) {
                MissionCategoryUiState.Loading -> CircularProgressIndicator(color = PixelColors.Diamond)
                is MissionCategoryUiState.Error ->
                    PublicationMetricsMessage(
                        error = state.error,
                        onRetry = onRetry.takeIf { state.error == AdminError.NoConnection || state.error == AdminError.ServerError },
                    )
                is MissionCategoryUiState.Success -> CategoryBars(state.categories)
            }
        }
    }
}

@Composable
private fun CategoryBars(categories: List<MissionCategoryShare>) {
    if (categories.isEmpty()) {
        Text("No hay misiones registradas.", style = PixelBodyStyle, color = PixelColors.MutedText)
        return
    }

    val percentFormat =
        remember {
            NumberFormat.getPercentInstance(Locale.forLanguageTag("es-CO")).apply { maximumFractionDigits = 1 }
        }
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(categories) { group ->
            CategoryBar(group, percentFormat)
        }
    }
}

@Composable
private fun CategoryBar(
    group: MissionCategoryShare,
    percentFormat: NumberFormat,
) {
    val label =
        when {
            group.category == null -> "Sin categoría"
            group.category.equals("Sin categoría", ignoreCase = true) -> "${group.category} (asignada)"
            else -> group.category
        }
    val percentage = percentFormat.format(group.share)
    val displayShare =
        if (percentage == percentFormat.format(0)) "< ${percentFormat.format(0.001)}" else percentage
    Column(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, style = PixelBodyStyle, color = PixelColors.Text)
        Text("${group.count} · $displayShare", style = PixelBodyStyle, color = PixelColors.MutedText)
        Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
            drawRect(PixelColors.Slot)
            drawRect(PixelColors.Diamond, size = Size(size.width * group.share.toFloat(), size.height))
        }
    }
}
