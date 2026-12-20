package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationSanction
import com.groovycow.misionessecundarias.domain.model.ReceivedUserReport
import com.groovycow.misionessecundarias.domain.model.ReportPriority
import com.groovycow.misionessecundarias.domain.model.ReportedUserAudit
import com.groovycow.misionessecundarias.ui.components.ModerationHeader
import com.groovycow.misionessecundarias.ui.components.PixelAccentPanel
import com.groovycow.misionessecundarias.ui.components.PixelChip
import com.groovycow.misionessecundarias.ui.components.PixelChipRow
import com.groovycow.misionessecundarias.ui.components.PixelData
import com.groovycow.misionessecundarias.ui.components.PixelLoading
import com.groovycow.misionessecundarias.ui.components.PixelMetaStyle
import com.groovycow.misionessecundarias.ui.components.PixelSection
import com.groovycow.misionessecundarias.ui.components.PixelStatPair
import com.groovycow.misionessecundarias.ui.components.PixelStatTile
import com.groovycow.misionessecundarias.ui.components.PixelStateMessage
import com.groovycow.misionessecundarias.ui.components.formatAppealDate
import com.groovycow.misionessecundarias.ui.components.formatShortDate
import com.groovycow.misionessecundarias.ui.components.priorityColor
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ReportedUserDetailScreen(
    report: ModerationReport,
    onBack: () -> Unit,
    viewModel: ReportedUserDetailViewModel = koinViewModel(key = "reported-user-${report.id}") { parametersOf(report) },
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(containerColor = PixelColors.Night) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ModerationHeader("EXPEDIENTE\nDE USUARIO", onBack)
            val contentModifier = Modifier.weight(1f).fillMaxWidth()
            when (val current = state) {
                ReportedUserDetailUiState.Loading -> PixelLoading(contentModifier)

                ReportedUserDetailUiState.AccessDenied ->
                    PixelStateMessage(
                        title = "Acceso restringido",
                        message = "Este expediente está disponible únicamente para moderadores autorizados.",
                        actionLabel = "Volver",
                        onAction = onBack,
                        modifier = contentModifier,
                    )

                is ReportedUserDetailUiState.Error ->
                    PixelStateMessage(
                        title = "No se pudo cargar",
                        message =
                            if (current.error == ModerationError.NoConnection) {
                                "Revisa tu conexión e inténtalo de nuevo."
                            } else {
                                "Ocurrió un error al consultar las denuncias y sanciones."
                            },
                        actionLabel = "Reintentar",
                        onAction = viewModel::load,
                        modifier = contentModifier,
                    )

                is ReportedUserDetailUiState.Success -> {
                    val audit = current.audit
                    if (audit == null) {
                        PixelStateMessage(
                            title = "Usuario no disponible",
                            message = "No se encontró el perfil asociado a este reporte.",
                            actionLabel = "Volver a reportes",
                            onAction = onBack,
                            modifier = contentModifier,
                        )
                    } else {
                        UserAuditContent(
                            audit = audit,
                            report = report,
                            onReportStatusChanged = viewModel::load,
                            onAccountSuspended = viewModel::load,
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UserAuditContent(
    audit: ReportedUserAudit,
    report: ModerationReport,
    onReportStatusChanged: () -> Unit,
    onAccountSuspended: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accountSuspended = audit.sanctions.any { it.sanctionType == "Suspensión de cuenta" && it.status == "Activa" }
    val accountDeactivated = audit.sanctions.any { it.sanctionType == "Desactivación de cuenta" && it.status == "Activa" }
    val effectiveReport = if (accountSuspended || accountDeactivated) report.copy(status = "Resuelto") else report
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ReportedProfileCard(
                audit = audit,
                report = report,
                accountStatus =
                    when {
                        accountDeactivated -> "Desactivada"
                        accountSuspended -> "Suspendida"
                        else -> "Activa"
                    },
            )
        }
        item {
            PixelStatPair(
                { PixelStatTile(audit.reports.size, "Denuncias", PixelColors.Gold, it) },
                { PixelStatTile(audit.sanctions.size, "Sanciones", PixelColors.Redstone, it) },
            )
        }
        item { PixelSection("ESTE REPORTE") }
        item {
            PixelAccentPanel(PixelColors.Gold) {
                ReportStatusAction(effectiveReport, onStatusUpdated = onReportStatusChanged)
                DismissReportAction(report = report, onDismissed = onReportStatusChanged)
            }
        }
        item { PixelSection("ACCIÓN SOBRE LA CUENTA", PixelColors.Redstone) }
        item {
            PixelAccentPanel(PixelColors.Redstone) {
                if (!accountDeactivated) {
                    ReportedUserSuspensionAction(
                        report = report,
                        accountStatus = if (accountSuspended) "Suspendida" else "Activa",
                        onSuspended = onAccountSuspended,
                    )
                    ModeratorDeactivateAccountAction(
                        report = report,
                        nickname = audit.profile.nickname ?: audit.profile.fullName ?: "este usuario",
                        onDeactivated = onAccountSuspended,
                    )
                } else {
                    Text("Cuenta desactivada.", style = PixelBodyStyle, color = PixelColors.Redstone)
                }
            }
        }
        item { PixelSection("DENUNCIAS RECIBIDAS · ${audit.reports.size}") }
        if (audit.reports.isEmpty()) {
            item { EmptyAuditSection("No se encontraron denuncias asociadas a este perfil.") }
        } else {
            items(audit.reports, key = { it.id }) { ReceivedReportCard(it) }
        }
        item { PixelSection("HISTORIAL DE SANCIONES · ${audit.sanctions.size}") }
        if (audit.sanctions.isEmpty()) {
            item { EmptyAuditSection("No hay sanciones previas registradas.") }
        } else {
            items(audit.sanctions, key = { it.id }) { SanctionCard(it) }
        }
    }
}

@Composable
private fun ReportedProfileCard(
    audit: ReportedUserAudit,
    report: ModerationReport,
    accountStatus: String,
) {
    PixelAccentPanel(PixelColors.Diamond) {
        Text(
            audit.profile.fullName ?: audit.profile.nickname ?: "Usuario",
            style = PixelTitleStyle,
            color = PixelColors.Text,
        )
        PixelChipRow {
            PixelChip("Cuenta $accountStatus", if (accountStatus == "Activa") PixelColors.Grass else PixelColors.Redstone)
        }
        PixelData("Alias", audit.profile.nickname)
        PixelData("Descripción pública", audit.profile.description)
        PixelData("Miembro desde", formatShortDate(audit.profile.createdAt))
        PixelData("Reporte investigado", "#${report.id.takeLast(8)}")
        Text(
            "Solo se muestran datos públicos y registros de moderación.",
            style = PixelMetaStyle,
            color = PixelColors.Stone,
        )
    }
}

@Composable
private fun ReceivedReportCard(report: ReceivedUserReport) {
    val color = priorityColor(ReportPriority.fromDbValue(report.priority))
    PixelAccentPanel(color) {
        PixelChipRow {
            PixelChip("Prioridad ${report.priority}", color)
            PixelChip(report.status, PixelColors.Stone)
        }
        Text(report.reason, style = PixelBodyStyle, color = PixelColors.Text)
        report.details?.takeIf(String::isNotBlank)?.let {
            Text(it, style = PixelBodyStyle, color = PixelColors.MutedText)
        }
        Text(
            formatAppealDate(report.createdAt).ifEmpty { "Fecha no disponible" },
            style = PixelMetaStyle,
            color = PixelColors.Stone,
        )
    }
}

@Composable
private fun SanctionCard(sanction: ModerationSanction) {
    PixelAccentPanel(if (sanction.status == "Activa") PixelColors.Redstone else PixelColors.Slot) {
        PixelChipRow {
            PixelChip(sanction.status, if (sanction.status == "Activa") PixelColors.Redstone else PixelColors.Stone)
        }
        Text(sanction.sanctionType, style = PixelBodyStyle, color = PixelColors.Text)
        Text(sanction.reason, style = PixelBodyStyle, color = PixelColors.MutedText)
        Text("Registrada: ${formatAppealDate(sanction.createdAt)}", style = PixelMetaStyle, color = PixelColors.Stone)
        sanction.endsAt?.let {
            Text("Hasta: ${formatAppealDate(it)}", style = PixelMetaStyle, color = PixelColors.Stone)
        }
    }
}

@Composable
private fun EmptyAuditSection(message: String) {
    PixelPanel { Text(message, style = PixelBodyStyle, color = PixelColors.MutedText) }
}
