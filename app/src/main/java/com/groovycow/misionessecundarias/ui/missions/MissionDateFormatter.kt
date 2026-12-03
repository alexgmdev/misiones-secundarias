package com.groovycow.misionessecundarias.ui.missions

import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Etiqueta visible cuando la fecha se acordará por votación en el foro (HU-022). */
const val CONSENSUS_DATE_LABEL: String = "Fecha por consensuar en foro"

/**
 * Formatea el timestamp almacenado en la zona horaria local de Cali.
 *
 * @param dateTime Fecha ISO de la misión, o `null` cuando se consensuará en el foro.
 * @return Fecha legible o la etiqueta de consenso.
 */
fun formatMissionDateTime(dateTime: String?): String {
    if (dateTime == null) return CONSENSUS_DATE_LABEL
    return runCatching {
        OffsetDateTime.parse(dateTime)
            .atZoneSameInstant(CALI_ZONE)
            .format(LOCAL_DATE_FORMAT)
    }.getOrDefault(dateTime)
}

private val CALI_ZONE: ZoneId = ZoneId.of("America/Bogota")
private val LOCAL_DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'a las' HH:mm", Locale("es", "CO"))
