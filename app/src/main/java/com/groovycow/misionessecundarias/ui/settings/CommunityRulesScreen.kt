package com.groovycow.misionessecundarias.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelGround
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle

/** Sección informativa de las normas comunitarias. */
data class CommunityRuleSection(
    /** Título de la sección. */
    val title: String,
    /** Texto explicativo en español. */
    val body: String,
)

/** Contenido estático de las normas de convivencia de la plataforma (HU-121). */
val COMMUNITY_RULES_SECTIONS: List<CommunityRuleSection> =
    listOf(
        CommunityRuleSection(
            title = "RESPETO EN LA COMUNIDAD",
            body =
                "Trata con respeto a publicadores, solucionadores y moderadores. No se permiten insultos, " +
                    "amenazas, acoso, discriminación ni suplantación de identidad dentro de las misiones, " +
                    "el foro o los mensajes privados.",
        ),
        CommunityRuleSection(
            title = "CONTENIDO PROHIBIDO",
            body =
                "Está prohibido publicar contenido ilegal, violento, sexual, de explotación de menores, " +
                    "de promoción de sustancias ilícitas o cualquier material que vulnere los derechos de " +
                    "otras personas. Las publicaciones infractoras se retiran de la plataforma.",
        ),
        CommunityRuleSection(
            title = "ACTIVIDADES DE RIESGO",
            body =
                "No publiques misiones que pongan en peligro la integridad física de los participantes, " +
                    "como trabajos en alturas sin protección, manejo de armas, actividades nocturnas en zonas " +
                    "inseguras o traslados fuera de Cali. La seguridad del grupo siempre es prioridad.",
        ),
        CommunityRuleSection(
            title = "REGLAS DE PUBLICACIÓN",
            body =
                "Describe la actividad con información veraz, indica el punto de encuentro en Cali, define un " +
                    "cupo máximo real y ofrece solo recompensas informativas, sin pagos ni pasarelas de dinero. " +
                    "Cancela o actualiza la misión cuando ya no pueda realizarse.",
        ),
        CommunityRuleSection(
            title = "CONSECUENCIAS Y APELACIONES",
            body =
                "El equipo de moderación puede ocultar una misión, suspender una cuenta o cancelar una " +
                    "publicación según la gravedad de la falta. Si tu cuenta es suspendida, puedes enviar una " +
                    "apelación desde la aplicación para que se reevalúe tu caso.",
        ),
    )

/**
 * Pantalla informativa y estática con las normas comunitarias de la plataforma (HU-121).
 *
 * @param onBack Acción para volver a Ajustes.
 */
@Composable
fun CommunityRulesScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(PixelColors.Night).statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = PixelColors.Edge)
            }
            Text("NORMAS", style = PixelTitleStyle, color = PixelColors.Text)
        }
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Conoce las conductas permitidas y prohibidas antes de participar en las misiones.",
                style = PixelBodyStyle,
                color = PixelColors.MutedText,
            )
            COMMUNITY_RULES_SECTIONS.forEach { section ->
                PixelPanel {
                    Text(section.title, style = PixelTitleStyle, color = PixelColors.Gold)
                    Spacer(Modifier.height(8.dp))
                    Text(section.body, style = PixelBodyStyle, color = PixelColors.Text)
                }
            }
        }
        PixelGround()
    }
}
