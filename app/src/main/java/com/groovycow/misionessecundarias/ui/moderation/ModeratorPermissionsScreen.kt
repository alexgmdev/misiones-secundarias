package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.ui.components.ModerationHeader
import com.groovycow.misionessecundarias.ui.components.PixelAccentPanel
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle

/** Bloque informativo de los permisos del moderador. */
data class ModeratorPermissionSection(
    /** Título del bloque. */
    val title: String,
    /** Frases breves, una por permiso o límite. */
    val items: List<String>,
    /** Color de la franja superior del bloque. */
    val accent: Color,
)

/** Contenido estático de los permisos y límites del rol de moderador (HU-120). */
val MODERATOR_PERMISSIONS_SECTIONS: List<ModeratorPermissionSection> =
    listOf(
        ModeratorPermissionSection(
            title = "LO QUE PUEDES HACER",
            accent = PixelColors.Grass,
            items =
                listOf(
                    "Revisar la cola de reportes de misiones, usuarios y comentarios.",
                    "Marcar un reporte en revisión o desestimarlo cuando carezca de sustento.",
                    "Consultar los antecedentes de un usuario: denuncias recibidas y sanciones.",
                    "Consultar las métricas del panel de control.",
                    "Revisar las apelaciones de cuentas suspendidas y aceptarlas o rechazarlas.",
                ),
        ),
        ModeratorPermissionSection(
            title = "SANCIONES QUE PUEDES APLICAR",
            accent = PixelColors.Redstone,
            items =
                listOf(
                    "Ocultar una misión de forma temporal en listas y búsquedas.",
                    "Suspender una misión de forma definitiva.",
                    "Suspender la cuenta de un usuario por una falta grave o reiterada.",
                    "Desactivar la cuenta de un usuario.",
                ),
        ),
        ModeratorPermissionSection(
            title = "LÍMITES DE TU ROL",
            accent = PixelColors.Gold,
            items =
                listOf(
                    "Toda sanción exige un motivo escrito y queda en la bitácora administrativa.",
                    "Tus acciones solo se aplican sobre reportes y casos reales de la plataforma.",
                    "No tienes acceso a las contraseñas ni a los datos privados de otras personas.",
                    "Las decisiones sobre una cuenta suspendida se revisan mediante la apelación del usuario.",
                ),
        ),
    )

/**
 * Pantalla informativa, estática y de solo lectura con los permisos del rol de moderador (HU-120).
 *
 * @param onBack Acción para volver al panel de control.
 */
@Composable
fun ModeratorPermissionsScreen(onBack: () -> Unit) {
    Scaffold(containerColor = PixelColors.Night) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            ModerationHeader("PERMISOS DE\nMODERADOR", onBack)
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Consulta qué acciones puedes aplicar y dentro de qué límites.",
                    style = PixelBodyStyle,
                    color = PixelColors.MutedText,
                )
                MODERATOR_PERMISSIONS_SECTIONS.forEach { section ->
                    PixelAccentPanel(section.accent) {
                        Text(section.title, style = PixelTitleStyle, color = section.accent)
                        section.items.forEach { item ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("•", style = PixelBodyStyle, color = section.accent)
                                Text(item, style = PixelBodyStyle, color = PixelColors.Text, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
