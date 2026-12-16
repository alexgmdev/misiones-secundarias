package com.groovycow.misionessecundarias.ui.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.domain.model.UserNotification
import org.koin.androidx.compose.koinViewModel

/**
 * Pantalla de Notificaciones con diseño Pixel Art Retro.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    viewModel: NotificationsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) { viewModel.load() }

    Scaffold(
        containerColor = PixelBg,
        topBar = {
            TopAppBar(
                title = { Text("NOTIFICACIONES", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::load) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar notificaciones", tint = PixelGold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PixelBg),
            )
        },
    ) { padding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding),
        ) {
            when (val current = state) {
                NotificationsUiState.Loading ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PixelGold)
                    }

                NotificationsUiState.Error ->
                    NotificationMessage(
                        modifier = Modifier.fillMaxSize(),
                        title = "NO SE PUDIERON CARGAR",
                        message = "Revisa tu conexión e inténtalo de nuevo.",
                        action = "REINTENTAR",
                        onClick = viewModel::load,
                    )

                is NotificationsUiState.Success -> {
                    val unreadCount = current.notifications.count { it.readAt == null }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item {
                            NotificationSummary(total = current.notifications.size, unread = unreadCount)
                        }
                        if (current.notifications.isEmpty()) {
                            item {
                                NotificationMessage(
                                    modifier = Modifier.fillMaxWidth(),
                                    title = "ESTÁS AL DÍA",
                                    message = "Aquí aparecerán los avisos sobre tus misiones y reportes.",
                                    action = "VOLVER",
                                    onClick = onBack,
                                )
                            }
                        } else {
                            items(current.notifications, key = { it.id }) { notification ->
                                NotificationCard(notification, onMarkRead = { viewModel.markAsRead(notification) })
                            }
                        }
                    }
                }
            }

            PixelGroundFooter(modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun NotificationSummary(
    total: Int,
    unread: Int,
) {
    PixelArtCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            Text("CENTRO DE AVISOS", color = PixelGold, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("$total avisos", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text("Actualizaciones de la plataforma", color = Color(0xFFA0AABF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier =
                        Modifier
                            .background(if (unread > 0) PixelGold else PixelCardBg)
                            .border(2.dp, PixelBorder)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "$unread nuevas",
                        color = if (unread > 0) PixelBorder else Color(0xFFA0AABF),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(
    notification: UserNotification,
    onMarkRead: () -> Unit,
) {
    val isUnread = notification.readAt == null
    PixelArtCard(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = if (isUnread) PixelCardBg else Color(0xFF161B30),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = notification.title,
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (isUnread) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier =
                            Modifier
                                .background(PixelGold)
                                .border(1.dp, PixelBorder)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text("NUEVA", color = PixelBorder, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(notification.message, color = Color(0xFFA0AABF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            notification.sourceReportId?.let {
                Spacer(Modifier.height(6.dp))
                Text("REPORTE #${it.takeLast(8)}", color = PixelBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = notification.createdAt.take(16).replace('T', ' '),
                    color = Color(0xFFA0AABF),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (!isUnread) {
                    Text("LEÍDA", color = Color(0xFFA0AABF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (isUnread) {
                Spacer(Modifier.height(10.dp))
                PixelArtButton(
                    onClick = onMarkRead,
                    backgroundColor = PixelGreen,
                    paddingHorizontal = 12.dp,
                    paddingVertical = 8.dp,
                ) {
                    Text(
                        text = "MARCAR COMO LEÍDA",
                        color = PixelBorder,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationMessage(
    modifier: Modifier,
    title: String,
    message: String,
    action: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        PixelArtCard(modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, color = PixelGold, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(message, color = Color(0xFFA0AABF), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                PixelArtButton(
                    onClick = onClick,
                    backgroundColor = PixelGreen,
                ) {
                    Text(
                        text = action,
                        color = PixelBorder,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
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
    shadowOffset: Dp = 4.dp,
    paddingHorizontal: Dp = 14.dp,
    paddingVertical: Dp = 10.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier =
            modifier.clickable(onClick = onClick),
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
private val PixelGrass = Color(0xFF5FB544)
private val PixelDirt = Color(0xFF6B4A2F)
