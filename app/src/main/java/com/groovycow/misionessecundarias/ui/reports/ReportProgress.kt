package com.groovycow.misionessecundarias.ui.reports

import com.groovycow.misionessecundarias.domain.model.PublicReportStatus

/** Total de pasos del seguimiento público de un reporte (recibido, en revisión, resuelto). */
internal const val REPORT_STEPS = 3

/**
 * Paso del seguimiento (1 a [REPORT_STEPS]) que corresponde al [status] público.
 *
 * Los estados internos "Desestimado" ya llegan aquí como [PublicReportStatus.RESOLVED].
 */
internal fun reportStep(status: PublicReportStatus): Int =
    when (status) {
        PublicReportStatus.RECEIVED -> 1
        PublicReportStatus.IN_REVIEW -> 2
        PublicReportStatus.RESOLVED -> REPORT_STEPS
    }

/** Etiqueta del chip de estado, en mayúsculas como en el kit pixel. */
internal fun reportChipLabel(status: PublicReportStatus): String = status.label.uppercase()
