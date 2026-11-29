package com.groovycow.misionessecundarias.ui.notifications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.UserNotification
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    viewModel: NotificationsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) { viewModel.load() }

    Scaffold(
        containerColor = NotificationSand,
        topBar = {
            TopAppBar(
                title = { Text("Notificaciones", color = NotificationForest, fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = NotificationForest)
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::load) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar notificaciones", tint = NotificationForest)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NotificationSand),
            )
        },
    ) { padding ->
        when (val current = state) {
            NotificationsUiState.Loading ->
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NotificationForest)
                }

            NotificationsUiState.Error ->
                NotificationMessage(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    title = "No se pudieron cargar las notificaciones",
                    message = "Revisa tu conexión e inténtalo de nuevo.",
                    action = "Reintentar",
                    onClick = viewModel::load,
                )

            is NotificationsUiState.Success -> {
                if (current.notifications.isEmpty()) {
                    NotificationMessage(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        title = "Estás al día",
                        message = "Aquí aparecerán los avisos sobre tus reportes.",
                        action = "Volver",
                        onClick = onBack,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(current.notifications, key = { it.id }) { notification ->
                            NotificationCard(notification, onMarkRead = { viewModel.markAsRead(notification) })
                        }
                    }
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (notification.readAt == null) NotificationCream else Color.White),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = notification.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    color = NotificationForest,
                    fontWeight = FontWeight.Bold,
                )
                if (notification.readAt == null) {
                    Text("Nueva", style = MaterialTheme.typography.labelSmall, color = NotificationCoral, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(notification.message, style = MaterialTheme.typography.bodyMedium, color = NotificationBrown)
            notification.sourceReportId?.let {
                Spacer(Modifier.height(4.dp))
                Text("Reporte #${it.takeLast(8)}", style = MaterialTheme.typography.labelSmall, color = NotificationBrown)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = notification.createdAt.take(16).replace('T', ' '),
                    style = MaterialTheme.typography.labelSmall,
                    color = NotificationBrown,
                )
                if (notification.readAt == null) {
                    TextButton(onClick = onMarkRead) { Text("Marcar leída", color = NotificationForest) }
                } else {
                    Text("Leída", style = MaterialTheme.typography.labelSmall, color = NotificationBrown)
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
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = NotificationForest,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = NotificationBrown, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = NotificationForest)) { Text(action) }
    }
}

private val NotificationForest = Color(0xFF214E34)
private val NotificationSand = Color(0xFFF7F3E8)
private val NotificationCream = Color(0xFFFFFCF3)
private val NotificationBrown = Color(0xFF594A3C)
private val NotificationCoral = Color(0xFFE85D3F)
