package com.groovycow.misionessecundarias.ui.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.domain.model.CollectibleFrame
import com.groovycow.misionessecundarias.domain.model.PlayerProgress
import com.groovycow.misionessecundarias.domain.model.Profile
import com.groovycow.misionessecundarias.domain.model.ProfileError
import com.groovycow.misionessecundarias.ui.components.FramedAvatar
import com.groovycow.misionessecundarias.ui.components.PixelXpBar
import com.groovycow.misionessecundarias.ui.components.XpDisplay
import com.groovycow.misionessecundarias.ui.components.framedContentSize
import com.groovycow.misionessecundarias.ui.profile.ProfileMessages
import com.groovycow.misionessecundarias.ui.profile.components.PixelAvatarBlock
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle

/** Morado del kit para el acceso al histórico (el kit aún no define amatista). */
private val Amethyst = Color(0xFFB07CF0)
private val OnAmethyst = Color(0xFF1B0B33)
private val AvatarSize = 112.dp

@Composable
internal fun MyProfileHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = PixelColors.Edge)
        }
        Spacer(Modifier.width(12.dp))
        Text("MI PERFIL", style = PixelTitleStyle, color = PixelColors.Text, modifier = Modifier.weight(1f))
    }
}

@Composable
internal fun ProfileBody(
    profile: Profile,
    progress: PlayerProgress,
    onEditProfile: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBackpack: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProfileIdentity(profile, XpDisplay.from(progress.xpTotal), progress.equippedFrame)
        profile.gender?.let { InfoPanel(title = "GÉNERO", body = ProfileMessages.genderLabel(it)) }
        InfoPanel(title = "DESCRIPCIÓN", body = profile.description?.takeIf { it.isNotBlank() })
        PixelButton(onClick = onEditProfile, modifier = Modifier.fillMaxWidth(), color = PixelColors.Gold) {
            Icon(Icons.Default.Edit, contentDescription = null, tint = PixelColors.OnGold)
            Spacer(Modifier.width(8.dp))
            Text("EDITAR PERFIL", style = PixelTitleStyle, color = PixelColors.OnGold)
        }
        PixelButton(onClick = onOpenBackpack, modifier = Modifier.fillMaxWidth(), color = PixelColors.Grass) {
            Text("MOCHILA", style = PixelTitleStyle, color = PixelColors.OnGrass)
        }
        PixelButton(onClick = onOpenHistory, modifier = Modifier.fillMaxWidth(), color = Amethyst) {
            Icon(Icons.Default.DateRange, contentDescription = null, tint = OnAmethyst)
            Spacer(Modifier.width(8.dp))
            Text("HISTÓRICO", style = PixelTitleStyle, color = OnAmethyst)
        }
    }
}

@Composable
private fun ProfileIdentity(
    profile: Profile,
    xp: XpDisplay,
    frame: CollectibleFrame?,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FramedAvatar(frame = frame, size = AvatarSize) {
            PixelAvatarBlock(photoUrl = profile.photoUrl, avatar = profile.avatarId, size = framedContentSize(frame, AvatarSize))
        }
        Text(
            text = profile.nickname.orEmpty(),
            style = PixelTitleStyle.copy(fontSize = 15.sp),
            color = PixelColors.Text,
            textAlign = TextAlign.Center,
        )
        Text(
            text = xp.fullLabel.uppercase(),
            style = PixelBodyStyle,
            color = PixelColors.OnGold,
            modifier = Modifier.background(PixelColors.Gold).padding(horizontal = 10.dp, vertical = 6.dp),
        )
        PixelXpBar(filledBlocks = xp.filledBlocks)
    }
}

@Composable
private fun InfoPanel(
    title: String,
    body: String?,
) {
    PixelPanel(color = PixelColors.Slot) {
        Text(text = title, style = PixelBodyStyle, color = PixelColors.Gold)
        if (body != null) {
            Text(text = body, style = PixelBodyStyle, color = PixelColors.Text, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
internal fun ProfileLoadingPanel() {
    PixelPanel {
        Text("Cargando tu perfil...", style = PixelBodyStyle, color = PixelColors.Text)
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(Modifier.fillMaxWidth().height(12.dp), color = PixelColors.Grass, trackColor = PixelColors.Slot)
    }
}

@Composable
internal fun ProfileErrorPanel(
    error: ProfileError,
    onRetry: () -> Unit,
) {
    PixelPanel {
        Text(ProfileMessages.error(error), style = PixelBodyStyle, color = PixelColors.Redstone)
        Spacer(Modifier.height(12.dp))
        PixelTextButton("REINTENTAR", onRetry, Modifier.fillMaxWidth(), PixelColors.Redstone, PixelColors.OnRedstone)
    }
}
