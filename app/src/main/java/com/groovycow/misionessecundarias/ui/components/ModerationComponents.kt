package com.groovycow.misionessecundarias.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.domain.model.ReportPriority
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelDialog
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import com.groovycow.misionessecundarias.ui.theme.pixelBlock
import java.text.SimpleDateFormat
import java.util.Locale

/** Texto secundario de las pantallas de moderación. */
val PixelMetaStyle = PixelBodyStyle.copy(fontSize = 8.sp, lineHeight = 14.sp)

/** Convierte el inicio `yyyy-MM-dd` de una marca de tiempo en "6 nov 2026"; devuelve vacío si no se puede leer. */
fun formatShortDate(value: String?): String {
    val date = value?.let { runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(it.take(10)) }.getOrNull() }
    return date?.let { SimpleDateFormat("d MMM yyyy", Locale("es", "CO")).format(it) }.orEmpty()
}

/** Color de cada nivel de prioridad de un reporte. */
fun priorityColor(priority: ReportPriority): Color =
    when (priority) {
        ReportPriority.ALTA -> PixelColors.Redstone
        ReportPriority.MEDIA -> PixelColors.Gold
        ReportPriority.BAJA -> PixelColors.Grass
    }

/** Encabezado con botón de volver, título de hasta dos líneas y acciones a la derecha. */
@Composable
fun ModerationHeader(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = PixelColors.Edge)
        }
        Text(
            text = title,
            style = PixelTitleStyle,
            color = PixelColors.Text,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        actions()
    }
}

/** Panel del kit con una franja de color en la parte superior. */
@Composable
fun PixelAccentPanel(
    accent: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth().padding(bottom = 5.dp).pixelBlock(PixelColors.Panel, highlight = 0.12f)) {
        Box(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp).height(4.dp).background(accent))
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

/** Etiqueta pequeña que nunca se parte en varias líneas. */
@Composable
fun PixelChip(
    label: String,
    color: Color,
) {
    Text(
        text = label.uppercase(),
        style = PixelMetaStyle,
        color = PixelColors.Edge,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.background(color).border(3.dp, PixelColors.Edge).padding(horizontal = 8.dp, vertical = 5.dp),
    )
}

/** Fila de etiquetas que pasa a la línea siguiente cuando no caben. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PixelChipRow(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

/** Rótulo que separa las secciones de una pantalla. */
@Composable
fun PixelSection(
    text: String,
    color: Color = PixelColors.Gold,
) {
    Text(text, style = PixelBodyStyle, color = color, modifier = Modifier.padding(top = 4.dp).semantics { heading() })
}

/** Dato con su rótulo encima; no se dibuja si el valor está vacío. */
@Composable
fun PixelData(
    label: String,
    value: String?,
) {
    if (value.isNullOrBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label.uppercase(), style = PixelMetaStyle, color = PixelColors.MutedText)
        Text(value, style = PixelBodyStyle, color = PixelColors.Text)
    }
}

/** Cifra grande con su descripción. */
@Composable
fun PixelStatTile(
    value: Int,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    PixelAccentPanel(color, modifier.semantics(mergeDescendants = true) {}) {
        Text(value.toString(), style = PixelTitleStyle.copy(fontSize = 18.sp, lineHeight = 24.sp), color = color)
        Text(label, style = PixelMetaStyle, color = PixelColors.MutedText)
    }
}

/** Dos cifras lado a lado con la misma altura. */
@Composable
fun PixelStatPair(
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        first(Modifier.weight(1f).fillMaxHeight())
        second(Modifier.weight(1f).fillMaxHeight())
    }
}

/** Botón a todo el ancho que se apaga mientras la acción no está disponible. */
@Composable
fun PixelActionButton(
    text: String,
    onClick: () -> Unit,
    color: Color = PixelColors.Stone,
    textColor: Color = PixelColors.Edge,
    enabled: Boolean = true,
) {
    PixelTextButton(
        text = text,
        onClick = if (enabled) onClick else ({}),
        modifier = Modifier.fillMaxWidth().semantics { if (!enabled) disabled() },
        color = if (enabled) color else PixelColors.Slot,
        textColor = if (enabled) textColor else PixelColors.MutedText,
    )
}

/** Opciones excluyentes de un filtro, en bloques que se acomodan en varias filas. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> PixelChoiceGroup(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label.uppercase(), style = PixelMetaStyle, color = PixelColors.MutedText)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (value, text) ->
                val isSelected = value == selected
                PixelButton(
                    onClick = { onSelect(value) },
                    modifier = Modifier.semantics { this.selected = isSelected },
                    color = if (isSelected) PixelColors.Gold else PixelColors.Slot,
                ) {
                    Text(
                        text.uppercase(),
                        style = PixelMetaStyle,
                        color = if (isSelected) PixelColors.OnGold else PixelColors.Text,
                    )
                }
            }
        }
    }
}

/** Indicador de carga centrado en el espacio disponible. */
@Composable
fun PixelLoading(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.size(32.dp), color = PixelColors.Gold)
    }
}

/** Aviso a pantalla completa (acceso restringido, error o contenido no disponible). */
@Composable
fun PixelStateMessage(
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(16.dp), verticalArrangement = Arrangement.Center) {
        PixelAccentPanel(PixelColors.Redstone) {
            Text(title.uppercase(), style = PixelTitleStyle, color = PixelColors.Redstone)
            Text(message, style = PixelBodyStyle, color = PixelColors.Text, textAlign = TextAlign.Start)
            PixelActionButton(actionLabel.uppercase(), onAction)
        }
    }
}

/** Confirmación de una suspensión definitiva, con su motivo obligatorio. */
@Composable
fun PixelReasonDialog(
    title: String,
    message: String,
    reason: String,
    onReasonChange: (String) -> Unit,
    isSaving: Boolean,
    error: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    PixelDialog(
        title = title,
        titleColor = PixelColors.Redstone,
        message = message,
        onDismiss = { if (!isSaving) onDismiss() },
        error = error,
    ) {
        PixelTextArea(
            label = "MOTIVO DE LA SUSPENSIÓN",
            value = reason,
            onValueChange = { if (it.length <= MAX_REASON) onReasonChange(it) },
            hint = "${reason.length} / $MAX_REASON",
            minHeight = 88.dp,
            enabled = !isSaving,
        )
        PixelActionButton(
            text = if (isSaving) "GUARDANDO..." else "CONFIRMAR SUSPENSIÓN",
            onClick = onConfirm,
            color = PixelColors.Redstone,
            textColor = PixelColors.OnRedstone,
            enabled = reason.isNotBlank() && !isSaving,
        )
        PixelActionButton("CANCELAR", onDismiss, enabled = !isSaving)
    }
}

private const val MAX_REASON = 500
