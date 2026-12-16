package com.groovycow.misionessecundarias.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.CollectibleFrame
import com.groovycow.misionessecundarias.ui.theme.PixelColors

/** Paleta de un marco: color base, luz (arriba/izquierda), sombra (abajo/derecha) y acento de los adornos. */
internal data class FramePalette(
    val base: Color,
    val light: Color,
    val dark: Color,
    val accent: Color,
)

internal fun CollectibleFrame.palette(): FramePalette =
    when (this) {
        CollectibleFrame.WOOD -> FramePalette(Color(0xFF8B5A2B), Color(0xFFB07A45), Color(0xFF5C3A1A), Color(0xFF5C3A1A))
        CollectibleFrame.BRONZE -> FramePalette(Color(0xFFCD7F32), Color(0xFFE8A867), Color(0xFF8A5220), Color(0xFFE8A867))
        CollectibleFrame.SILVER -> FramePalette(Color(0xFFC0C7D6), Color(0xFFFFFFFF), Color(0xFF7A8296), Color(0xFFFFFFFF))
        CollectibleFrame.GOLD -> FramePalette(PixelColors.Gold, Color(0xFFFFE08A), Color(0xFFB07F12), PixelColors.Redstone)
        CollectibleFrame.DIAMOND -> FramePalette(PixelColors.Diamond, Color(0xFFBDE6FF), Color(0xFF2C7BB6), Color(0xFFFFFFFF))
    }

private const val GRID_DIVISOR = 24f
private const val RING_UNITS = 3

private fun pixelUnit(size: Dp): Dp = maxOf(2.dp, size / GRID_DIVISOR)

/**
 * Lado disponible para el contenido de un [FramedAvatar] de [size]: sin marco es todo el lado;
 * con marco se descuenta el grosor (`3·unit`) por cada lado.
 */
fun framedContentSize(
    frame: CollectibleFrame?,
    size: Dp,
): Dp = if (frame == null) size else size - pixelUnit(size) * RING_UNITS * 2

/**
 * Envuelve [content] con un marco pixel coleccionable. Dibuja en una rejilla de "píxeles" de
 * `unit = max(2.dp, size/24)`; el marco es siempre cuadrado y mide `3·unit` de grosor.
 * Con `frame = null` solo se muestra el contenido, sin cambio visual.
 *
 * @param frame Marco a dibujar, o null para no dibujar ninguno.
 * @param size Lado total (incluye el marco).
 * @param modifier Modificador del contenedor.
 * @param content Contenido; use [framedContentSize] para dimensionarlo.
 */
@Composable
fun FramedAvatar(
    frame: CollectibleFrame?,
    size: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (frame == null) {
        Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) { content() }
        return
    }
    val ring = pixelUnit(size) * RING_UNITS
    Box(
        modifier =
            modifier
                .size(size)
                .drawBehind { drawFrame(frame.palette(), frame, pixelUnit(size).toPx()) }
                .padding(ring),
        contentAlignment = Alignment.Center,
    ) { content() }
}

private fun DrawScope.rect(
    color: Color,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
) = drawRect(color, Offset(x, y), Size(w, h))

private fun DrawScope.drawFrame(
    palette: FramePalette,
    frame: CollectibleFrame,
    u: Float,
) {
    val s = size.width
    rect(PixelColors.Edge, 0f, 0f, s, s)
    rect(palette.base, u, u, s - 2 * u, s - 2 * u)
    // luz arriba/izquierda y sombra abajo/derecha
    rect(palette.light, u, u, s - 2 * u, u)
    rect(palette.light, u, u, u, s - 2 * u)
    rect(palette.dark, u, s - 2 * u, s - 2 * u, u)
    rect(palette.dark, s - 2 * u, u, u, s - 2 * u)
    rect(PixelColors.Edge, RING_UNITS * u, RING_UNITS * u, s - 2 * RING_UNITS * u, s - 2 * RING_UNITS * u)
    when (frame) {
        CollectibleFrame.WOOD -> drawGrain(palette, u, s)
        CollectibleFrame.BRONZE -> drawCorners(palette.accent, u, s, 1f)
        CollectibleFrame.SILVER -> drawDoubleBevel(palette, u, s)
        CollectibleFrame.GOLD -> {
            drawDoubleBevel(palette, u, s)
            drawCorners(palette.accent, u, s, 2f)
        }
        CollectibleFrame.DIAMOND -> {
            drawDoubleBevel(palette, u, s)
            drawSparkles(palette.accent, u, s)
        }
    }
}

private fun DrawScope.drawGrain(
    palette: FramePalette,
    u: Float,
    s: Float,
) {
    var x = 2 * u
    while (x < s - 3 * u) {
        rect(palette.accent, x, u, u, 2 * u)
        rect(palette.accent, x, s - 3 * u, u, 2 * u)
        x += RING_UNITS * u
    }
}

private fun DrawScope.drawCorners(
    color: Color,
    u: Float,
    s: Float,
    units: Float,
) {
    val d = units * u
    rect(color, u, u, d, d)
    rect(color, s - u - d, u, d, d)
    rect(color, u, s - u - d, d, d)
    rect(color, s - u - d, s - u - d, d, d)
}

private fun DrawScope.drawDoubleBevel(
    palette: FramePalette,
    u: Float,
    s: Float,
) {
    val inner = 2 * u
    rect(palette.light, inner, inner, s - 2 * inner, u / 2)
    rect(palette.light, inner, inner, u / 2, s - 2 * inner)
    rect(palette.dark, inner, s - inner - u / 2, s - 2 * inner, u / 2)
    rect(palette.dark, s - inner - u / 2, inner, u / 2, s - 2 * inner)
}

private fun DrawScope.drawSparkles(
    color: Color,
    u: Float,
    s: Float,
) {
    val quarter = (s / u / 4).toInt() * u
    rect(color, quarter, u, u, u)
    rect(color, 3 * quarter, s - 2 * u, u, u)
    rect(color, u, 3 * quarter, u, u)
    rect(color, s - 2 * u, quarter, u, u)
}
