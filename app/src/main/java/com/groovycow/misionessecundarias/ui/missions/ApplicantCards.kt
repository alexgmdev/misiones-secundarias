package com.groovycow.misionessecundarias.ui.missions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.groovycow.misionessecundarias.domain.model.CollectibleFrame
import com.groovycow.misionessecundarias.domain.model.MissionApplicant
import com.groovycow.misionessecundarias.ui.components.FramedAvatar
import com.groovycow.misionessecundarias.ui.components.framedContentSize
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle

/** Misión que se está gestionando y barra de cupos ocupados. */
@Composable
internal fun CapacityPanel(
    missionTitle: String,
    board: ApplicantsBoard,
) {
    PixelPanel {
        Text(missionTitle, style = PixelTitleStyle, color = PixelColors.Text)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Cupos ocupados", style = PixelBodyStyle, color = PixelColors.MutedText, modifier = Modifier.weight(1f))
            Text("${board.acceptedCount} / ${board.maxParticipants}", style = PixelTitleStyle, color = PixelColors.Grass)
        }
        Spacer(Modifier.height(8.dp))
        val blocks = board.maxParticipants.coerceIn(1, MAX_BLOCKS)
        val filled = (board.acceptedCount * blocks) / board.maxParticipants.coerceAtLeast(1)
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .background(PixelColors.Edge)
                    .padding(4.dp)
                    .semantics { contentDescription = "${board.acceptedCount} de ${board.maxParticipants} cupos ocupados" },
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            repeat(blocks) { index ->
                Box(Modifier.weight(1f).height(10.dp).background(if (index < filled) PixelColors.Grass else PixelColors.Slot))
            }
        }
    }
}

private const val MAX_BLOCKS = 20

/** Pestañas con contador. */
@Composable
internal fun ApplicantTabs(
    board: ApplicantsBoard,
    selected: ApplicantTab,
    onSelect: (ApplicantTab) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ApplicantTab.entries.forEach { tab ->
            val on = tab == selected
            val color =
                when {
                    !on -> PixelColors.Panel
                    tab == ApplicantTab.PENDING -> PixelColors.Gold
                    tab == ApplicantTab.TEAM -> PixelColors.Grass
                    else -> PixelColors.Stone
                }
            val textColor = if (on) PixelColors.Edge else PixelColors.Text
            PixelButton(onClick = { onSelect(tab) }, modifier = Modifier.weight(1f), color = color) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(tab.label, style = PixelBodyStyle, color = textColor)
                    Text(board.inTab(tab).size.toString(), style = PixelTitleStyle, color = textColor)
                }
            }
        }
    }
}

/** Tarjeta de una postulación. */
@Composable
internal fun ApplicantCard(
    applicant: MissionApplicant,
    board: ApplicantsBoard,
    isUpdating: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onOpenProfile: () -> Unit,
    extraContent: @Composable () -> Unit = {},
    frame: CollectibleFrame? = null,
) {
    val nickname = applicant.profile.nickname?.takeIf { it.isNotBlank() }
    PixelPanel {
        Row(verticalAlignment = Alignment.Top) {
            ApplicantAvatar(applicant, frame)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(nickname ?: applicant.profile.fullName, style = PixelTitleStyle, color = PixelColors.Text)
                if (nickname != null && nickname != applicant.profile.fullName) {
                    Text(applicant.profile.fullName, style = PixelBodyStyle, color = PixelColors.MutedText)
                }
                Text("Se postuló el ${formatAppliedAt(applicant.appliedAt)}", style = PixelBodyStyle, color = PixelColors.MutedText)
                Text(applicant.status, style = PixelBodyStyle, color = statusColor(applicant.status))
            }
        }
        Spacer(Modifier.height(10.dp))
        PixelTextButton(
            text = "VER PERFIL",
            onClick = onOpenProfile,
            modifier = Modifier.fillMaxWidth(),
            color = PixelColors.Night,
            textColor = PixelColors.Diamond,
        )
        extraContent()
        if (board.showsDecisions && ApplicantTab.of(applicant.status) == ApplicantTab.PENDING) {
            Spacer(Modifier.height(8.dp))
            DecisionButtons(board.canAccept, isUpdating, onAccept, onReject)
            if (!board.canAccept) {
                Spacer(Modifier.height(6.dp))
                Text(
                    if (board.isFull) "Cupo completo: no puedes aceptar a nadie más." else "La misión ya no admite nuevos aceptados.",
                    style = PixelBodyStyle,
                    color = PixelColors.MutedText,
                )
            }
        }
    }
}

private fun statusColor(status: String): Color =
    when (ApplicantTab.of(status)) {
        ApplicantTab.PENDING -> PixelColors.Gold
        ApplicantTab.TEAM -> PixelColors.Grass
        ApplicantTab.REJECTED -> PixelColors.Redstone
    }

@Composable
private fun DecisionButtons(
    canAccept: Boolean,
    isUpdating: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
) {
    if (isUpdating) {
        Box(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(28.dp), color = PixelColors.Grass)
        }
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (canAccept) {
            PixelTextButton("ACEPTAR", onAccept, Modifier.weight(1f), PixelColors.Grass, PixelColors.OnGrass)
        } else {
            DisabledSlot("ACEPTAR", Modifier.weight(1f))
        }
        PixelTextButton("RECHAZAR", onReject, Modifier.weight(1f), PixelColors.Redstone, PixelColors.OnRedstone)
    }
}

/** Ranura con el aspecto de un botón desactivado. */
@Composable
private fun DisabledSlot(
    text: String,
    modifier: Modifier,
) {
    Box(
        modifier = modifier.heightIn(min = 48.dp).background(PixelColors.Edge).border(2.dp, PixelColors.Slot).padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = PixelTitleStyle, color = PixelColors.MutedText, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ApplicantAvatar(
    applicant: MissionApplicant,
    collectible: CollectibleFrame?,
) {
    FramedAvatar(frame = collectible, size = 48.dp) {
        ApplicantAvatarContent(applicant, framedContentSize(collectible, 48.dp))
    }
}

@Composable
private fun ApplicantAvatarContent(
    applicant: MissionApplicant,
    side: Dp,
) {
    val name = applicant.profile.nickname ?: applicant.profile.fullName
    val frame = Modifier.size(side).background(PixelColors.Diamond).border(4.dp, PixelColors.Edge)
    if (!applicant.profile.avatarUrl.isNullOrBlank()) {
        AsyncImage(
            model = applicant.profile.avatarUrl,
            contentDescription = "Foto de perfil de $name",
            modifier = frame.padding(4.dp),
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(modifier = frame, contentAlignment = Alignment.Center) {
            Text(name.trim().take(1).uppercase(), style = PixelTitleStyle, color = PixelColors.Edge)
        }
    }
}
