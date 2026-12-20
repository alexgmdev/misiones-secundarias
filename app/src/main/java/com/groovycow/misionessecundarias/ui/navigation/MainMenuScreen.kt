package com.groovycow.misionessecundarias.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.R
import com.groovycow.misionessecundarias.domain.model.PlayerProgress
import com.groovycow.misionessecundarias.ui.components.PixelXpBar
import com.groovycow.misionessecundarias.ui.components.XpAnimationPlan
import com.groovycow.misionessecundarias.ui.components.XpDisplay
import com.groovycow.misionessecundarias.ui.theme.MinimumTouchTarget

enum class MainMenuDestination(
    val title: String,
    val description: String,
) {
    PROFILE("Mi perfil", "Consulta y administra tu información personal"),
    AVATAR("Personalizar avatar", "Configura la apariencia de tu avatar"),
    HISTORY("Historial", "Consulta tus misiones anteriores"),
    COLLECTIONS("Mochila", "Revisa tus elementos y reconocimientos"),
    SETTINGS("Ajustes", "Configura las preferencias de la aplicación"),
    SEARCH_MISSIONS("Buscar misiones", "Encuentra oportunidades de colaboración"),
    PUBLISH_MISSION("Publicar misión", "Solicita colaboración para una actividad"),
    MY_APPLICATIONS("Estado de mis postulaciones", "Consulta tus solicitudes y su estado"),
    ADMIN_PANEL("Panel administrativo", "Supervisión y métricas operativas de la plataforma"),
}

@Composable
fun MainMenuScreen(
    onNavigate: (MainMenuDestination) -> Unit,
    onOpenNotifications: () -> Unit = {},
    unreadNotifications: Int = 0,
    username: String? = null,
    avatar: (@Composable () -> Unit)? = null,
    showAdminPanel: Boolean = false,
    progress: PlayerProgress = PlayerProgress.EMPTY,
    onXpAnimationFinished: (Int) -> Unit = {},
) {
    Scaffold(containerColor = PixelBg) { paddingValues ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(top = 20.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Header superior: Perfil + Ajustes / Notificaciones
                HeaderSection(
                    username = username,
                    avatar = avatar,
                    onNavigate = onNavigate,
                    onOpenNotifications = onOpenNotifications,
                    unreadNotifications = unreadNotifications,
                )

                // Tarjeta de Nivel y XP
                XpLevelCard(
                    xpTotal = progress.xpTotal,
                    animateFromXp = XpAnimationPlan.startXp(progress.xpTotal, progress.unseenXpBefore),
                    onAnimationFinished = { onXpAnimationFinished(progress.xpTotal) },
                )

                // Título principal retro
                TitleSection()

                // Botón principal: VER MISIONES (Verde con icono ic_compass)
                PixelArtButton(
                    onClick = { onNavigate(MainMenuDestination.SEARCH_MISSIONS) },
                    backgroundColor = PixelGreen,
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(R.drawable.ic_compass),
                                contentDescription = null,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(36.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "VER MISIONES",
                                color = PixelBorder,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Encontrá tu próxima aventura",
                            color = PixelBorder,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // Fila con 2 botones principales: PUBLICAR MISIÓN (Dorado) + MIS MISIONES (Azul)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PixelArtButton(
                        onClick = { onNavigate(MainMenuDestination.PUBLISH_MISSION) },
                        backgroundColor = PixelGold,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = PixelBorder,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "PUBLICAR\nMISIÓN",
                                color = PixelBorder,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 16.sp,
                            )
                        }
                    }

                    PixelArtButton(
                        onClick = { onNavigate(MainMenuDestination.MY_APPLICATIONS) },
                        backgroundColor = PixelBlue,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.List,
                                contentDescription = null,
                                tint = PixelBorder,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "MIS\nMISIONES",
                                color = PixelBorder,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 16.sp,
                            )
                        }
                    }
                }

                // Botón HISTORIAL (Lila)
                PixelArtButton(
                    onClick = { onNavigate(MainMenuDestination.HISTORY) },
                    backgroundColor = PixelPurple,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "⏱",
                            fontSize = 22.sp,
                            color = PixelBorder,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "HISTORIAL",
                            color = PixelBorder,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }

                // Panel Administrativo (Lila) si corresponde
                if (showAdminPanel) {
                    PixelArtButton(
                        onClick = { onNavigate(MainMenuDestination.ADMIN_PANEL) },
                        backgroundColor = PixelPurple,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "🛡",
                                fontSize = 22.sp,
                                color = PixelBorder,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "PANEL ADMINISTRATIVO",
                                color = PixelBorder,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }

            // Suelo decorativo estilo Pixel Art al final
            PixelGroundFooter(modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun HeaderSection(
    username: String?,
    avatar: (@Composable () -> Unit)?,
    onNavigate: (MainMenuDestination) -> Unit,
    onOpenNotifications: () -> Unit,
    unreadNotifications: Int,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Tarjeta de Perfil
        PixelArtCard(
            modifier =
                Modifier
                    .weight(1f)
                    .clickable(role = Role.Button) { onNavigate(MainMenuDestination.PROFILE) }
                    .sizeIn(minHeight = MinimumTouchTarget),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier =
                        Modifier
                            .size(42.dp)
                            .background(PixelBlue)
                            .border(2.dp, PixelBorder),
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatar != null) {
                        avatar()
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_profile),
                            contentDescription = null,
                            tint = PixelBorder,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = username?.takeIf { it.isNotBlank() }?.uppercase() ?: "TU NOMBRE",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Ver perfil",
                        color = Color(0xFFA0AABF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Botón Ajustes con icono ic_settings
        PixelArtButton(
            onClick = { onNavigate(MainMenuDestination.SETTINGS) },
            backgroundColor = PixelCardBg,
            modifier = Modifier.size(52.dp),
            shadowOffset = 4.dp,
            paddingHorizontal = 6.dp,
            paddingVertical = 6.dp,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_settings),
                contentDescription = "Ajustes",
                tint = Color.Unspecified,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Botón Notificaciones con badge pixel art
        Box {
            PixelArtButton(
                onClick = onOpenNotifications,
                backgroundColor = PixelCardBg,
                modifier =
                    Modifier.size(52.dp).semantics {
                        if (unreadNotifications > 0) stateDescription = "$unreadNotifications sin leer"
                    },
                shadowOffset = 4.dp,
                paddingHorizontal = 10.dp,
                paddingVertical = 10.dp,
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = "Notificaciones",
                    tint = Color.White,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (unreadNotifications > 0) {
                Box(
                    modifier =
                        Modifier
                            .size(18.dp)
                            .clearAndSetSemantics { }
                            .offset(x = 36.dp, y = (-2).dp)
                            .background(Color(0xFFE85D3F))
                            .border(2.dp, PixelBorder),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = unreadNotifications.coerceAtMost(9).toString(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

/**
 * Tarjeta de nivel y XP del menú. Si [animateFromXp] no es nulo anima la XP desde ese valor hasta [xpTotal]
 * (la barra se vacía al subir de nivel) y al terminar invoca [onAnimationFinished].
 */
@Composable
private fun XpLevelCard(
    xpTotal: Int,
    animateFromXp: Int?,
    onAnimationFinished: () -> Unit,
) {
    val fraction = remember { Animatable(if (animateFromXp == null) 1f else 0f) }
    LaunchedEffect(xpTotal, animateFromXp) {
        if (animateFromXp != null) {
            fraction.snapTo(0f)
            fraction.animateTo(1f, tween(durationMillis = XP_ANIMATION_MILLIS, easing = LinearEasing))
            onAnimationFinished()
        }
    }
    val shownXp =
        if (animateFromXp == null) xpTotal else XpAnimationPlan.xpAt(animateFromXp, xpTotal, fraction.value)
    val display = XpDisplay.from(shownXp)
    PixelArtCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = display.levelTitle,
                    color = PixelGold,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = display.xpLabel,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            PixelXpBar(filledBlocks = display.filledBlocks)

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = display.remainingLabel,
                color = Color(0xFFA0AABF),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private const val XP_ANIMATION_MILLIS = 1200

@Composable
private fun TitleSection() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "MISIONES SECUNDARIAS",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            letterSpacing = 1.sp,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Reunite, jugá y construí con otros",
            color = Color(0xFFA0AABF),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PixelArtCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = PixelCardBg,
    borderColor: Color = PixelBorder,
    borderWidth: Dp = 4.dp,
    shadowOffset: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .offset(x = shadowOffset, y = shadowOffset)
                    .background(borderColor),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(backgroundColor)
                    .border(borderWidth, borderColor)
                    .padding(14.dp),
            content = content,
        )
    }
}

@Composable
private fun PixelArtButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = PixelCardBg,
    borderColor: Color = PixelBorder,
    borderWidth: Dp = 4.dp,
    shadowOffset: Dp = 6.dp,
    paddingHorizontal: Dp = 14.dp,
    paddingVertical: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier =
            modifier
                .clickable(role = Role.Button, onClick = onClick)
                .sizeIn(minWidth = MinimumTouchTarget, minHeight = MinimumTouchTarget),
    ) {
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .offset(x = shadowOffset, y = shadowOffset)
                    .background(borderColor),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(backgroundColor)
                    .border(borderWidth, borderColor)
                    .padding(horizontal = paddingHorizontal, vertical = paddingVertical),
            content = content,
        )
    }
}

@Composable
private fun PixelGroundFooter(modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .height(24.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(PixelGrass),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .background(PixelDirt),
        )
    }
}

// Colores de la paleta Pixel Art
private val PixelBg = Color(0xFF12172A)
private val PixelCardBg = Color(0xFF1E2542)
private val PixelBorder = Color(0xFF0B0D18)
private val PixelGreen = Color(0xFF6FD45A)
private val PixelGold = Color(0xFFF2B632)
private val PixelBlue = Color(0xFF5BB3F0)
private val PixelPurple = Color(0xFFB79CF5)
private val PixelGrass = Color(0xFF5FB544)
private val PixelDirt = Color(0xFF6B4A2F)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeaturePlaceholderScreen(
    title: String,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
        ) {
        }
    }
}
