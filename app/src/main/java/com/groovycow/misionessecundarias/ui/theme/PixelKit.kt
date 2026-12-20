package com.groovycow.misionessecundarias.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** Colores del kit visual pixel v0.2. */
object PixelColors {
    val Night = Color(0xFF12172A)
    val Panel = Color(0xFF1E2542)
    val Slot = Color(0xFF2E3760)
    val Edge = Color(0xFF0B0D18)
    val Shadow = Color(0xFF05060D)
    val Grass = Color(0xFF6FD45A)
    val Gold = Color(0xFFF2B632)
    val Diamond = Color(0xFF5BB3F0)
    val Redstone = Color(0xFFEF5B45)
    val Stone = Color(0xFF8D96B8)
    val Text = Color(0xFFFFFFFF)
    val MutedText = Color(0xFFB9C2EE)
    val OnGrass = Color(0xFF0B1A0B)
    val OnGold = Color(0xFF1F1400)
    val OnDiamond = Color(0xFF06182B)
    val OnRedstone = Color(0xFF1F0603)
    val GroundGrass = Color(0xFF5FB544)
    val Dirt = Color(0xFF6B4A2F)
}

/** Fuente de títulos y botones. */
val PixelTitleStyle = TextStyle(fontFamily = PressStartFontFamily, fontSize = 11.sp, lineHeight = 17.sp)

/** Fuente de lectura: la misma que usa el resto de la aplicación. */
val PixelBodyStyle = TextStyle(fontFamily = PressStartFontFamily, fontSize = 10.sp, lineHeight = 17.sp)

internal val MinimumTouchTarget = 49.dp

private val BorderWidth = 4.dp
private val ShadowDepth = 5.dp

/** Bloque con borde negro, luz arriba y sombra inferior. */
fun Modifier.pixelBlock(
    color: Color,
    depth: Dp = ShadowDepth,
    highlight: Float = 0.3f,
): Modifier =
    this
        .drawBehind {
            drawRect(PixelColors.Shadow, topLeft = Offset(0f, depth.toPx()), size = size)
        }
        .background(color)
        .drawWithContent {
            val edge = BorderWidth.toPx()
            drawRect(Color.White.copy(alpha = highlight), Offset(edge, edge), Size(size.width - edge * 2, edge))
            drawRect(Color.Black.copy(alpha = 0.18f), Offset(edge, size.height - edge * 2), Size(size.width - edge * 2, edge))
            drawContent()
        }
        .border(BorderWidth, PixelColors.Edge)

/** Botón de bloque que se hunde al tocarlo. */
@Composable
fun PixelButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = PixelColors.Stone,
    role: Role = Role.Button,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        modifier =
            modifier
                .padding(bottom = ShadowDepth)
                .offset(y = if (pressed) ShadowDepth else 0.dp)
                .pixelBlock(color, depth = if (pressed) 0.dp else ShadowDepth)
                .clickable(interactionSource = interaction, indication = null, role = role, onClick = onClick)
                .sizeIn(minWidth = MinimumTouchTarget, minHeight = MinimumTouchTarget)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Botón de bloque con una etiqueta en la fuente de títulos. */
@Composable
fun PixelTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = PixelColors.Stone,
    textColor: Color = PixelColors.Edge,
    role: Role = Role.Button,
) {
    PixelButton(onClick = onClick, modifier = modifier, color = color, role = role) {
        Text(text = text, style = PixelTitleStyle, color = textColor, textAlign = TextAlign.Center)
    }
}

/** Panel índigo del kit. */
@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    color: Color = PixelColors.Panel,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(bottom = ShadowDepth)
                .pixelBlock(color, highlight = 0.12f)
                .padding(horizontal = 14.dp, vertical = 14.dp),
        content = content,
    )
}

/** Aviso modal con el estilo del kit; [actions] aporta los botones. */
@Composable
fun PixelDialog(
    title: String,
    titleColor: Color,
    message: String,
    onDismiss: () -> Unit,
    error: String? = null,
    actions: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        PixelPanel {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = PixelTitleStyle, color = titleColor)
                Text(message, style = PixelBodyStyle, color = PixelColors.Text)
                error?.let { Text(it, style = PixelBodyStyle, color = PixelColors.Redstone) }
                actions()
            }
        }
    }
}

/** Franja de pasto y tierra al pie de la pantalla. */
@Composable
fun PixelGround(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(8.dp).background(PixelColors.GroundGrass))
        Box(
            Modifier
                .fillMaxWidth()
                .height(16.dp)
                .background(PixelColors.Dirt)
                .drawBehind {
                    val stripe = 16.dp.toPx()
                    var x = stripe
                    while (x < size.width) {
                        drawRect(Color.Black.copy(alpha = 0.14f), Offset(x, 0f), Size(stripe, size.height))
                        x += stripe * 2
                    }
                },
        )
    }
}
