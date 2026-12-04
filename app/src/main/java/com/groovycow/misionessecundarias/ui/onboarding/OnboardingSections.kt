package com.groovycow.misionessecundarias.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import com.groovycow.misionessecundarias.ui.theme.pixelBlock

/** Contenido de una página de la guía: bloque con ícono y panel con título y cuerpo. */
@Composable
internal fun OnboardingPageContent(page: OnboardingPage) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.padding(bottom = 5.dp).size(120.dp).pixelBlock(page.color),
            contentAlignment = Alignment.Center,
        ) {
            Icon(page.icon, contentDescription = null, tint = PixelColors.Edge, modifier = Modifier.size(64.dp))
        }
        Spacer(modifier = Modifier.height(20.dp))
        PixelPanel {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = page.title.uppercase(),
                    style = PixelTitleStyle.copy(fontSize = 13.sp),
                    color = page.color,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = page.body,
                    style = PixelBodyStyle.copy(fontSize = 9.sp, lineHeight = 16.sp),
                    color = PixelColors.Text,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Fila de cuadrados pixel: el actual en Gold, los demás en Slot. */
@Composable
internal fun PageIndicators(
    current: Int,
    total: Int,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        repeat(total) { i ->
            Box(
                modifier =
                    Modifier
                        .size(12.dp)
                        .background(if (i == current) PixelColors.Gold else PixelColors.Slot)
                        .border(2.dp, PixelColors.Edge)
                        .semantics { contentDescription = "Página ${i + 1} de $total" },
            )
        }
    }
}
