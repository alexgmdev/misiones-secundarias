package com.groovycow.misionessecundarias.ui.missions

import com.groovycow.misionessecundarias.domain.model.MissionApplicant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Pestañas de la gestión de postulantes. */
enum class ApplicantTab(val label: String) {
    PENDING("NUEVAS"),
    TEAM("EQUIPO"),
    REJECTED("NO VAN"),
    ;

    companion object {
        /** Pestaña con la que se abre la vista según el estado de la misión. */
        fun initialFor(missionStatus: String): ApplicantTab = if (missionStatus in OPEN_STATUSES) PENDING else TEAM

        /** Pestaña en la que aparece una postulación. */
        fun of(applicationStatus: String): ApplicantTab =
            when (applicationStatus) {
                "Postulado" -> PENDING
                "Aceptado" -> TEAM
                else -> REJECTED
            }
    }
}

private val OPEN_STATUSES = setOf("Publicada", "Asignada")

/** Reglas de la vista: pestañas, cupos y decisiones que la base de datos admite. */
data class ApplicantsBoard(
    val applicants: List<MissionApplicant>,
    val maxParticipants: Int,
    val missionStatus: String,
) {
    private val applicantsByTab = applicants.groupBy { ApplicantTab.of(it.status) }

    val acceptedCount: Int = inTab(ApplicantTab.TEAM).size

    val isFull: Boolean = acceptedCount >= maxParticipants

    /** Solo las misiones publicadas o asignadas admiten decisiones sobre pendientes. */
    val showsDecisions: Boolean = missionStatus in OPEN_STATUSES

    /** Aceptar exige que la misión siga publicada y quede cupo; rechazar basta con [showsDecisions]. */
    val canAccept: Boolean = missionStatus == "Publicada" && !isFull

    fun inTab(tab: ApplicantTab): List<MissionApplicant> = applicantsByTab[tab].orEmpty()
}

private val APPLIED_AT_FORMAT = DateTimeFormatter.ofPattern("d 'de' MMMM 'a las' HH:mm", Locale("es", "CO"))
private val APPLIED_AT_ZONE = ZoneId.of("America/Bogota")

/** Fecha de postulación en hora de Cali; devuelve el texto original si no se puede leer. */
fun formatAppliedAt(appliedAt: String): String =
    runCatching { OffsetDateTime.parse(appliedAt).atZoneSameInstant(APPLIED_AT_ZONE).format(APPLIED_AT_FORMAT) }
        .getOrDefault(appliedAt)
