package com.groovycow.misionessecundarias.ui.missions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.model.PublisherReputation
import com.groovycow.misionessecundarias.ui.applications.ApplicationUiState
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import com.groovycow.misionessecundarias.ui.theme.pixelBlock
import java.util.Locale

/** Etiqueta de color con borde de bloque. */
@Composable
internal fun DetailTag(
    text: String,
    color: Color,
) {
    Text(
        text = text,
        style = PixelBodyStyle,
        color = PixelColors.Edge,
        modifier = Modifier.background(color).border(2.dp, PixelColors.Edge).padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** Tarjeta del publicador; al tocarla abre su perfil público. */
@Composable
internal fun PublisherCard(
    publisherName: String?,
    reputation: PublisherReputation?,
    onClick: () -> Unit,
) {
    PixelPanel(modifier = Modifier.clickable(onClickLabel = "Ver perfil del publicador", onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(48.dp).pixelBlock(PixelColors.Diamond, depth = 0.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Person, contentDescription = null, tint = PixelColors.Edge)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Publicado por", style = PixelBodyStyle, color = PixelColors.MutedText)
                Text(publisherName ?: "Usuario desconocido", style = PixelTitleStyle, color = PixelColors.Text)
                reputation?.let {
                    Text("★ ${it.average} · ${it.total} valoraciones", style = PixelBodyStyle, color = PixelColors.Gold)
                }
            }
            Text(">", style = PixelTitleStyle, color = PixelColors.MutedText)
        }
    }
}

/** Bloques de fecha y cupos. */
@Composable
internal fun MissionFacts(
    dateText: String,
    maxParticipants: Int,
    hasWaitingList: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FactSlot("CUÁNDO", dateText, null, Modifier.weight(3f))
        FactSlot("CUPOS", "$maxParticipants máximo", if (hasWaitingList) "Con lista de espera" else null, Modifier.weight(2f))
    }
}

@Composable
private fun FactSlot(
    title: String,
    value: String,
    note: String?,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.fillMaxHeight().background(PixelColors.Edge).border(2.dp, PixelColors.Slot).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = PixelBodyStyle, color = PixelColors.MutedText)
        Text(value, style = PixelBodyStyle, color = PixelColors.Text)
        note?.let { Text(it, style = PixelBodyStyle, color = PixelColors.MutedText) }
    }
}

/** Sección con título dorado y un panel de texto. */
@Composable
internal fun DetailSection(
    title: String,
    text: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = PixelTitleStyle, color = PixelColors.Gold)
        PixelPanel { Text(text, style = PixelBodyStyle, color = PixelColors.Text) }
    }
}

/** Ubicación de la misión; el punto de encuentro solo se muestra a quien corresponde. */
@Composable
internal fun MissionLocationSection(
    isRemote: Boolean,
    approximateZone: String,
    meetingPoint: String?,
    mode: MissionDetailMode,
    exactLocationState: ExactMissionLocationState,
    onRetryExactLocation: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("UBICACIÓN", style = PixelTitleStyle, color = PixelColors.Gold)
        if (isRemote) {
            PixelPanel {
                Text("Esta misión es remota y no requiere una ubicación física.", style = PixelBodyStyle, color = PixelColors.Text)
            }
        } else if (mode == MissionDetailMode.ACCEPTED) {
            ExactMeetingPoint(exactLocationState, onRetryExactLocation)
        } else {
            PixelZoneMap()
            if (mode.revealsMeetingPoint) {
                PixelPanel {
                    Text("PUNTO DE ENCUENTRO", style = PixelTitleStyle, color = PixelColors.Grass)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        meetingPoint?.takeIf { it.isNotBlank() } ?: "Punto de encuentro por definir.",
                        style = PixelBodyStyle,
                        color = PixelColors.Text,
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = PixelColors.MutedText, modifier = Modifier.size(18.dp))
                    Text(
                        "$approximateZone. La dirección exacta se revela al ser aceptado.",
                        style = PixelBodyStyle,
                        color = PixelColors.MutedText,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExactMeetingPoint(
    state: ExactMissionLocationState,
    onRetry: () -> Unit,
) {
    when (state) {
        ExactMissionLocationState.Loading -> BusyIndicator()
        ExactMissionLocationState.Unavailable, ExactMissionLocationState.Error ->
            PixelPanel {
                val message =
                    if (state == ExactMissionLocationState.Error) {
                        "No pudimos consultar la ubicación exacta."
                    } else {
                        "La ubicación exacta no está disponible."
                    }
                Text(message, style = PixelBodyStyle, color = PixelColors.Text)
                Spacer(Modifier.height(8.dp))
                PixelTextButton("REINTENTAR", onRetry)
            }
        is ExactMissionLocationState.Available -> {
            val position = state.location.point
            MeetingPointMap(
                point = position,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .border(4.dp, PixelColors.Edge)
                        .padding(4.dp)
                        .semantics { contentDescription = "Mapa del punto de encuentro exacto" },
            )
            PixelPanel {
                Text("PUNTO DE ENCUENTRO", style = PixelTitleStyle, color = PixelColors.Grass)
                Spacer(Modifier.height(8.dp))
                Text(
                    state.location.meetingPoint?.takeIf { it.isNotBlank() } ?: "Dirección por definir.",
                    style = PixelBodyStyle,
                    color = PixelColors.Text,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    String.format(Locale.ROOT, "Latitud %.6f · Longitud %.6f", position.latitude, position.longitude),
                    style = PixelBodyStyle,
                    color = PixelColors.Text,
                )
            }
        }
    }
}

/** Dibujo de zona aproximada; no representa calles reales. */
@Composable
private fun PixelZoneMap() {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .border(4.dp, PixelColors.Edge)
                .padding(4.dp)
                .semantics { contentDescription = "Zona aproximada de la misión" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(PixelColors.GroundGrass)
            val cell = 24.dp.toPx()
            var x = cell
            while (x < size.width) {
                drawRect(Color.Black.copy(alpha = 0.08f), Offset(x, 0f), Size(2.dp.toPx(), size.height))
                x += cell
            }
            drawRect(Color(0xFF4A90D9), Offset(0f, size.height * 0.58f), Size(size.width, cell))
            drawRect(Color(0xFFC8B07A), Offset(size.width * 0.3f, 0f), Size(cell, size.height))
            val zone = 60.dp.toPx()
            val corner = Offset(size.width * 0.55f, size.height * 0.2f)
            drawRect(PixelColors.Gold.copy(alpha = 0.55f), corner, Size(zone, zone))
            drawRect(
                PixelColors.Edge,
                corner,
                Size(zone, zone),
                style = Stroke(4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f))),
            )
        }
    }
}

/** Acciones disponibles en el detalle de una misión. */
internal data class MissionDetailActions(
    val onApply: () -> Unit,
    val onMarkOnWay: () -> Unit,
    val onValidateArrival: () -> Unit,
    val canValidateArrival: Boolean,
    val onManageApplicants: () -> Unit,
    val onEditMission: () -> Unit,
    val onPublishMission: () -> Unit,
)

/** Pie fijo con la acción principal según el rol. */
@Composable
internal fun MissionActionBar(
    mode: MissionDetailMode,
    state: ApplicationUiState,
    canEdit: Boolean,
    isPublishing: Boolean,
    publishError: MissionError?,
    actions: MissionDetailActions,
) {
    Column(
        modifier = Modifier.fillMaxWidth().background(PixelColors.Panel).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (mode) {
            MissionDetailMode.CHECKING -> BusyIndicator()
            MissionDetailMode.VISITOR ->
                if (state.isSubmitting) {
                    BusyIndicator()
                } else {
                    PrimaryButton("POSTULARME", PixelColors.Grass, PixelColors.OnGrass, actions.onApply)
                }
            MissionDetailMode.APPLICATION_SENT -> StatusSlot("POSTULACIÓN ENVIADA", PixelColors.Grass)
            MissionDetailMode.ACCEPTED -> AttendanceSteps(state, actions)
            MissionDetailMode.PUBLISHER -> {
                PrimaryButton("GESTIONAR POSTULANTES", PixelColors.Diamond, PixelColors.OnDiamond, actions.onManageApplicants)
                if (canEdit) PrimaryButton("EDITAR MISIÓN", PixelColors.Stone, PixelColors.Edge, actions.onEditMission)
            }
            MissionDetailMode.DRAFT -> {
                if (isPublishing) {
                    BusyIndicator()
                } else {
                    PrimaryButton("PUBLICAR MISIÓN", PixelColors.Gold, PixelColors.OnGold, actions.onPublishMission)
                }
                publishError?.let { Text(it.toMessage(), style = PixelBodyStyle, color = PixelColors.Redstone) }
            }
        }
    }
}

@Composable
private fun AttendanceSteps(
    state: ApplicationUiState,
    actions: MissionDetailActions,
) {
    Text("PANEL DE ASISTENCIA", style = PixelTitleStyle, color = PixelColors.Gold)
    if (state.isOnWay) {
        StatusSlot("✓ VAS EN CAMINO", PixelColors.Grass)
    } else if (!state.isUpdatingStatus) {
        PrimaryButton("1. VOY EN CAMINO", PixelColors.Gold, PixelColors.OnGold, actions.onMarkOnWay)
    }
    when {
        state.isUpdatingStatus -> BusyIndicator()
        state.hasArrived -> StatusSlot("✓ ¡LLEGADA REGISTRADA!", PixelColors.Grass)
        state.isOnWay && actions.canValidateArrival ->
            PrimaryButton("2. MARCAR LLEGADA (GPS < 50 m)", PixelColors.Grass, PixelColors.OnGrass, actions.onValidateArrival)
        else -> StatusSlot("2. MARCAR LLEGADA (GPS < 50 m)", PixelColors.MutedText)
    }
}

@Composable
private fun PrimaryButton(
    text: String,
    color: Color,
    textColor: Color,
    onClick: () -> Unit,
) {
    PixelTextButton(text = text, onClick = onClick, modifier = Modifier.fillMaxWidth(), color = color, textColor = textColor)
}

/** Estado informativo con forma de ranura; no se puede tocar. */
@Composable
private fun StatusSlot(
    text: String,
    color: Color,
) {
    Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).background(PixelColors.Edge).border(2.dp, PixelColors.Slot).padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = PixelTitleStyle, color = color, textAlign = TextAlign.Center)
    }
}

@Composable
private fun BusyIndicator() {
    Box(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), color = PixelColors.Grass)
    }
}
