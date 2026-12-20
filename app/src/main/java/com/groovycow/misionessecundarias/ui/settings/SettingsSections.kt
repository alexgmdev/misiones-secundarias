package com.groovycow.misionessecundarias.ui.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import com.groovycow.misionessecundarias.ui.theme.pixelBlock

private val Amethyst = Color(0xFFB07CF0)
private val OnAmethyst = Color(0xFF1B0B33)
private val DangerText = Color(0xFFFF9A8C)
private val RowTitleStyle = TextStyle(fontFamily = PixelTitleStyle.fontFamily, fontSize = 9.sp, lineHeight = 14.sp)
private val RowSubtitleStyle = TextStyle(fontFamily = PixelTitleStyle.fontFamily, fontSize = 7.sp, lineHeight = 12.sp)

/** Encabezado con botón de volver y el título "AJUSTES". */
@Composable
internal fun SettingsHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = PixelColors.Edge)
        }
        Spacer(Modifier.width(12.dp))
        Text("AJUSTES", style = PixelTitleStyle, color = PixelColors.Text, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = RowSubtitleStyle, color = PixelColors.MutedText, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String,
    blockColor: Color,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    PixelPanel(modifier = Modifier.clickable(role = Role.Button, onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).pixelBlock(blockColor, depth = 2.dp), contentAlignment = Alignment.Center) { icon() }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = RowTitleStyle, color = PixelColors.Text)
                Text(subtitle, style = RowSubtitleStyle, color = PixelColors.MutedText)
            }
        }
    }
}

@Composable
private fun IconBlock(
    icon: ImageVector,
    tint: Color,
) {
    Icon(icon, contentDescription = null, tint = tint)
}

/** Secciones "Seguridad y privacidad" y "Ayuda". */
@Composable
internal fun SettingsInfoSections(
    onChangePassword: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenMyReports: () -> Unit,
    onOpenCommunityRules: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenSupportInbox: () -> Unit,
) {
    SectionLabel("SEGURIDAD Y PRIVACIDAD")
    SettingsRow("CAMBIAR CONTRASEÑA", "Actualiza la contraseña de tu cuenta.", PixelColors.Diamond, onChangePassword) {
        IconBlock(Icons.Default.Lock, PixelColors.OnDiamond)
    }
    SettingsRow("PRIVACIDAD", "Cómo se tratan tu ubicación y tus datos.", PixelColors.Grass, onOpenPrivacyPolicy) {
        IconBlock(Icons.Default.Info, PixelColors.OnGrass)
    }
    SettingsRow("MIS REPORTES", "Estado de los reportes que enviaste.", PixelColors.Gold, onOpenMyReports) {
        IconBlock(Icons.Default.Warning, PixelColors.OnGold)
    }
    SectionLabel("COMUNIDAD")
    SettingsRow("NORMAS DE LA PLATAFORMA", "Conductas permitidas y prohibidas.", PixelColors.Diamond, onOpenCommunityRules) {
        IconBlock(Icons.Default.Star, PixelColors.OnDiamond)
    }
    SectionLabel("AYUDA")
    SettingsRow("BUZÓN DE QUEJAS Y RECLAMOS", "Consultas, fallas y sugerencias.", PixelColors.Gold, onOpenSupportInbox) {
        IconBlock(Icons.Default.Email, PixelColors.OnGold)
    }
    SettingsRow("VER GUÍA DE LA APP", "Misiones, postulaciones y convivencia.", Amethyst, onOpenGuide) {
        Text("?", style = PixelTitleStyle, color = OnAmethyst)
    }
}

/** Sección "Cuenta": cerrar sesión y desactivar cuenta. */
@Composable
internal fun SettingsAccountSection(
    isSigningOut: Boolean,
    onSignOut: () -> Unit,
    onDeactivate: () -> Unit,
) {
    SectionLabel("CUENTA")
    PixelButton(
        onClick = if (isSigningOut) ({}) else onSignOut,
        modifier = Modifier.fillMaxWidth().semantics { if (isSigningOut) disabled() },
        color = if (isSigningOut) PixelColors.Slot else PixelColors.Stone,
    ) {
        if (isSigningOut) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = PixelColors.Text, strokeWidth = 2.dp)
        } else {
            Text("CERRAR SESIÓN", style = PixelTitleStyle, color = PixelColors.Edge, textAlign = TextAlign.Center)
        }
    }
    DeactivateAccountButton(onClick = onDeactivate, enabled = !isSigningOut)
}

@Composable
private fun DeactivateAccountButton(
    onClick: () -> Unit,
    enabled: Boolean,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { if (!enabled) disabled() }
                .border(4.dp, if (enabled) PixelColors.Redstone else PixelColors.Slot)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "ELIMINAR / DESACTIVAR CUENTA",
            style = PixelBodyStyle,
            color = if (enabled) DangerText else PixelColors.MutedText,
            textAlign = TextAlign.Center,
        )
    }
}
