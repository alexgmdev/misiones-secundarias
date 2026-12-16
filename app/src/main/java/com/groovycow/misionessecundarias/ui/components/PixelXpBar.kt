package com.groovycow.misionessecundarias.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.ui.theme.PixelColors

/**
 * Barra de XP pixel de [XP_BAR_BLOCKS] bloques.
 *
 * @param filledBlocks Cantidad de bloques llenos (0 a [XP_BAR_BLOCKS]).
 * @param height Alto de la barra.
 */
@Composable
fun PixelXpBar(
    filledBlocks: Int,
    modifier: Modifier = Modifier,
    height: Dp = 20.dp,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(height)
                .background(PixelColors.Night)
                .border(2.dp, PixelColors.Edge)
                .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (block in 1..XP_BAR_BLOCKS) {
            val isFilled = block <= filledBlocks
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (isFilled) PixelColors.Gold else PixelColors.Night)
                        .border(1.dp, if (isFilled) PixelColors.Edge else Color.Transparent),
            )
        }
    }
}
