package com.groovycow.misionessecundarias.ui.profile.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.HistoryRole
import com.groovycow.misionessecundarias.domain.model.MissionHistoryEntry
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val EMPTY_SECTION = "Aún no hay registros"
private val DATE_FORMAT = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale("es", "CO"))

/** Texto para misiones cuya fecha se acordará por votación (HU-022). */
private const val DATE_PENDING_TEXT = "Fecha por acordar"

private data class ChipStyle(
    val label: String,
    val color: Color,
    val onColor: Color,
)

private fun statusStyle(status: String): ChipStyle =
    when (status) {
        "Completada" -> ChipStyle(status, PixelColors.Grass, PixelColors.OnGrass)
        "En progreso" -> ChipStyle(status, PixelColors.Diamond, PixelColors.OnDiamond)
        "Cancelada" -> ChipStyle(status, PixelColors.Redstone, PixelColors.OnRedstone)
        else -> ChipStyle(status, PixelColors.Stone, PixelColors.Edge)
    }

private fun roleStyle(role: HistoryRole): ChipStyle =
    if (role == HistoryRole.PUBLISHER) {
        ChipStyle("PUBLICADOR", PixelColors.Gold, PixelColors.OnGold)
    } else {
        ChipStyle("SOLUCIONADOR", PixelColors.Diamond, PixelColors.OnDiamond)
    }

/** Tarjeta pixel expandible de una misión del historial. */
@Composable
internal fun HistoryCard(
    entry: MissionHistoryEntry,
    expanded: Boolean,
    logbook: LogbookUiState?,
    onToggle: () -> Unit,
) {
    val status = statusStyle(entry.status)
    PixelPanel {
        Box(Modifier.fillMaxWidth().height(6.dp).background(status.color))
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .semantics {
                        role = Role.Button
                        stateDescription = if (expanded) "Expandida" else "Contraída"
                    }
                    .clickable(onClick = onToggle)
                    .padding(top = 10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip(roleStyle(entry.role))
                Chip(status)
            }
            Spacer(Modifier.height(8.dp))
            Text(entry.title, style = PixelTitleStyle, color = PixelColors.Text)
            Spacer(Modifier.height(6.dp))
            Text(formatDate(entry.dateTime), style = PixelBodyStyle, color = PixelColors.MutedText)
            Spacer(Modifier.height(4.dp))
            Text(if (expanded) "▲ OCULTAR" else "▼ VER MÁS", style = PixelBodyStyle, color = PixelColors.Gold)
        }
        if (expanded) {
            Spacer(Modifier.height(10.dp))
            ExpandedDetail(entry, logbook)
        }
    }
}

@Composable
private fun Chip(style: ChipStyle) {
    Text(
        text = style.label,
        style = PixelBodyStyle,
        color = style.onColor,
        modifier = Modifier.background(style.color).padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun ExpandedDetail(
    entry: MissionHistoryEntry,
    logbook: LogbookUiState?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        entry.description?.let { InsetSection("DESCRIPCIÓN", it) }
        entry.requirements?.takeIf { it.isNotBlank() }?.let { InsetSection("REQUERIMIENTOS", it) }
        val sections = logbook?.sections
        if (logbook?.isLoading == true) {
            CircularProgressIndicator(Modifier.size(28.dp), color = PixelColors.Grass, strokeWidth = 3.dp)
        }
        InsetSection("BITÁCORA OFICIAL", sections?.official ?: EMPTY_SECTION)
        val words = sections?.participants.orEmpty()
        InsetPanel("PALABRAS DE PARTICIPANTES") {
            if (words.isEmpty()) {
                Text(EMPTY_SECTION, style = PixelBodyStyle, color = PixelColors.Text)
            } else {
                words.forEach { Text("${it.authorName}: ${it.text}", style = PixelBodyStyle, color = PixelColors.Text) }
            }
        }
    }
}

@Composable
private fun InsetSection(
    title: String,
    body: String,
) {
    InsetPanel(title) { Text(body, style = PixelBodyStyle, color = PixelColors.Text) }
}

@Composable
private fun InsetPanel(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().background(PixelColors.Slot).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, style = PixelBodyStyle, color = PixelColors.Gold)
        content()
    }
}

private fun formatDate(iso: String?): String =
    iso?.let { runCatching { OffsetDateTime.parse(it).format(DATE_FORMAT) }.getOrDefault(it) } ?: DATE_PENDING_TEXT
