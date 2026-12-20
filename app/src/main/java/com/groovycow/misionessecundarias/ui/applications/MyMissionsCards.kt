package com.groovycow.misionessecundarias.ui.applications

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.MyApplication
import com.groovycow.misionessecundarias.ui.missions.live.SolverLiveActions
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Morado del kit para las misiones completadas (el kit aún no define amatista). */
private val Amethyst = Color(0xFFB07CF0)
private val OnAmethyst = Color(0xFF1B0B33)

/** Acciones de una tarjeta de "Mis misiones". */
internal data class MyMissionCardActions(
    val isCancelling: Boolean,
    val onCancel: () -> Unit,
    val onRate: () -> Unit,
    val onVerify: () -> Unit,
    val onOpenSummary: () -> Unit,
    val refreshAfterVerification: Boolean,
    val onLeftMission: (String) -> Unit,
)

private data class KindStyle(
    val accent: Color,
    val chip: String,
    val onAccent: Color,
)

private fun MyApplication.kindStyle(): KindStyle =
    when (myMissionCardKind()) {
        MyMissionCardKind.IN_PROGRESS -> KindStyle(PixelColors.Diamond, "EN CURSO", PixelColors.OnDiamond)
        MyMissionCardKind.ASSIGNED -> KindStyle(PixelColors.Grass, "¡ACEPTADO!", PixelColors.OnGrass)
        MyMissionCardKind.WAITING -> KindStyle(PixelColors.Gold, "ESPERANDO", PixelColors.OnGold)
        MyMissionCardKind.DONE -> KindStyle(Amethyst, "COMPLETADA", OnAmethyst)
        MyMissionCardKind.CLOSED ->
            KindStyle(PixelColors.Redstone, applicationStatusLabel(status).uppercase(Locale("es", "CO")), PixelColors.OnRedstone)
    }

/** Tarjeta pixel de una postulación del solucionador. */
@Composable
internal fun MyMissionCard(
    application: MyApplication,
    actions: MyMissionCardActions,
    pauseNotice: String?,
) {
    val kind = application.myMissionCardKind()
    val style = application.kindStyle()
    val muted = kind == MyMissionCardKind.CLOSED
    PixelPanel(color = if (muted) PixelColors.Night else PixelColors.Panel) {
        Box(Modifier.fillMaxWidth().height(6.dp).background(style.accent))
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = application.mission.title,
                style = PixelTitleStyle,
                color = if (muted) PixelColors.MutedText else PixelColors.Text,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            StatusChip(style)
        }
        Spacer(Modifier.height(6.dp))
        Text(formatMissionDate(application.mission.dateTime), style = PixelBodyStyle, color = PixelColors.MutedText)
        pauseNotice?.let {
            Spacer(Modifier.height(10.dp))
            Text(
                text = it,
                style = PixelBodyStyle,
                color = PixelColors.Gold,
                modifier = Modifier.background(PixelColors.Slot).padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
        KindContent(application, kind, actions)
    }
}

@Composable
private fun StatusChip(style: KindStyle) {
    Text(
        text = style.chip,
        style = PixelBodyStyle,
        color = style.onAccent,
        modifier = Modifier.background(style.accent).padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun KindContent(
    application: MyApplication,
    kind: MyMissionCardKind,
    actions: MyMissionCardActions,
) {
    // Cubre también el aviso "Misión cancelada" de una misión aceptada (no-op en otros estados).
    if (kind == MyMissionCardKind.IN_PROGRESS || kind == MyMissionCardKind.ASSIGNED) SolverLiveActions(application, actions.onLeftMission)
    if (isApplicationCancellable(application)) {
        Spacer(Modifier.height(12.dp))
        CancelButton(application, actions)
    }
    if (kind == MyMissionCardKind.DONE) {
        Spacer(Modifier.height(12.dp))
        ParticipantReflectionSection(
            missionId = application.missionId,
            refreshAfterVerification = actions.refreshAfterVerification,
            onVerify = actions.onVerify,
            onOpenSummary = actions.onOpenSummary,
        )
        Spacer(Modifier.height(12.dp))
        PixelTextButton("CALIFICAR PUBLICADOR", actions.onRate, Modifier.fillMaxWidth(), Amethyst, OnAmethyst)
    }
}

@Composable
private fun CancelButton(
    application: MyApplication,
    actions: MyMissionCardActions,
) {
    if (actions.isCancelling) {
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(28.dp), color = PixelColors.Redstone, strokeWidth = 3.dp)
        }
        return
    }
    PixelTextButton(
        text = if (application.status == "Aceptado") "Salir de la misión" else "Cancelar postulación",
        onClick = actions.onCancel,
        modifier = Modifier.fillMaxWidth(),
        color = PixelColors.Redstone,
        textColor = PixelColors.OnRedstone,
    )
}

/** Mensaje vacío de una pestaña o de la lista completa. */
@Composable
internal fun MyMissionsEmptyTab(tab: MyMissionsTab) {
    val text =
        when (tab) {
            MyMissionsTab.ACTIVE -> "Aún no tienes misiones activas. Cuando te acepten en una, aparecerá aquí."
            MyMissionsTab.WAITING -> "No tienes postulaciones en espera."
            MyMissionsTab.HISTORY -> "Todavía no tienes misiones en tu historial."
        }
    PixelPanel { Text(text, style = PixelBodyStyle, color = PixelColors.Text) }
}

internal fun formatMissionDate(dateTimeIso: String?): String {
    if (dateTimeIso == null) return "Fecha por consensuar en foro"
    return runCatching {
        OffsetDateTime.parse(dateTimeIso).format(
            DateTimeFormatter.ofPattern("d 'de' MMMM 'a las' HH:mm", Locale("es", "CO")),
        )
    }.getOrDefault(dateTimeIso)
}

internal fun isApplicationCancellable(application: MyApplication): Boolean =
    runCatching {
        val missionHasNotStarted =
            application.mission.dateTime?.let { dateTime ->
                OffsetDateTime.parse(dateTime).isAfter(OffsetDateTime.now())
            } ?: true
        val cancellableMission =
            application.mission.status == "Publicada" ||
                application.mission.status == "Asignada"
        val cancellableApplication =
            application.status == "Postulado" ||
                application.status == "Aceptado"
        missionHasNotStarted && cancellableMission && cancellableApplication
    }.getOrDefault(false)
