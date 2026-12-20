package com.groovycow.misionessecundarias.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelGround
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import kotlinx.coroutines.launch

/** Las cuatro páginas de la guía inicial (HU-013). */
internal val ONBOARDING_PAGES: List<OnboardingPage> =
    listOf(
        OnboardingPage(
            title = "Misiones de campo",
            body = "Explora el mapa de Cali y encuentra misiones presenciales cerca de ti para ayudar a otras personas.",
            icon = Icons.Default.LocationOn,
            color = PixelColors.Grass,
        ),
        OnboardingPage(
            title = "Misiones remotas",
            body = "Algunas misiones se resuelven desde cualquier lugar: ayuda a distancia sin moverte de casa.",
            icon = Icons.Default.Home,
            color = PixelColors.Diamond,
        ),
        OnboardingPage(
            title = "Postulaciones",
            body =
                "Postúlate a las misiones que te interesen y el publicador elegirá a quién aceptar. " +
                    "Sigue su estado en Mis postulaciones.",
            icon = Icons.Default.Person,
            color = PixelColors.Gold,
        ),
        OnboardingPage(
            title = "Moderación y convivencia",
            body =
                "Trata a todos con respeto. Las misiones y los usuarios pueden ser reportados y revisados " +
                    "para mantener una comunidad segura.",
            icon = Icons.Default.Warning,
            color = PixelColors.Redstone,
        ),
    )

/**
 * Guía de bienvenida de 4 páginas (HU-013), sin persistencia, con el estilo pixel.
 *
 * @param fromSettings `true` si se abrió desde Ajustes → Ayuda.
 * @param onFinish Se invoca al terminar u omitir (y al volver) con el destino resuelto.
 */
@Composable
fun OnboardingScreen(
    fromSettings: Boolean,
    onFinish: (fromSettings: Boolean) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_PAGES.size })
    val scope = rememberCoroutineScope()
    val close = { onFinish(fromSettings) }
    BackHandler(onBack = close)
    val current = pagerState.currentPage

    Column(modifier = Modifier.fillMaxSize().background(PixelColors.Night).statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "GUÍA · ${current + 1}/${ONBOARDING_PAGES.size}",
                style = PixelTitleStyle,
                color = PixelColors.MutedText,
                modifier = Modifier.weight(1f),
            )
            if (OnboardingFlow.showSkip(current)) {
                PixelTextButton(text = "OMITIR", onClick = close)
            }
        }
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
            OnboardingPageContent(ONBOARDING_PAGES[index])
        }
        PageIndicators(current = current, total = ONBOARDING_PAGES.size)
        Spacer(modifier = Modifier.height(16.dp))
        PixelButton(
            onClick = {
                if (OnboardingFlow.isLastPage(current)) {
                    close()
                } else {
                    scope.launch { pagerState.animateScrollToPage(OnboardingFlow.nextPage(current)) }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            color = PixelColors.Grass,
        ) {
            Text(
                OnboardingFlow.primaryLabel(current).uppercase(),
                style = PixelTitleStyle,
                color = PixelColors.OnGrass,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        PixelGround()
    }
}
