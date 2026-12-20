package com.groovycow.misionessecundarias.domain.model

/** Destino de un reporte de moderación: una misión o un usuario. */
sealed interface ReportTarget {
    /** UUID de la misión o del usuario reportado. */
    val id: String

    /** Valor de `target_type` en `moderation_reports`. */
    val dbType: String

    /** Misión reportada (HU-098). */
    data class Mission(override val id: String) : ReportTarget {
        override val dbType: String = "Misión"
    }

    /** Usuario reportado (HU-099). */
    data class User(override val id: String) : ReportTarget {
        override val dbType: String = "Usuario"
    }
}

/**
 * Catálogo fijo de motivos de reporte, guardado como texto en `reason`.
 *
 * @property label Texto mostrado al usuario y guardado en la base de datos.
 * @property forMission `true` si aplica a misiones; `false` si aplica a usuarios.
 * @property isHighPriority `true` si el servidor asigna prioridad `Alta`.
 * @property isOther `true` para "Otro", que exige una descripción.
 */
enum class ReportReason(
    val label: String,
    val forMission: Boolean,
    val isHighPriority: Boolean = false,
    val isOther: Boolean = false,
) {
    FALSE_INFORMATION("Información falsa", forMission = true),
    SCAM("Estafa o fraude", forMission = true),
    DANGEROUS_ACTIVITY("Actividad peligrosa", forMission = true, isHighPriority = true),
    INAPPROPRIATE_CONTENT("Contenido inapropiado", forMission = true),
    MISSION_OTHER("Otro", forMission = true, isOther = true),
    DISRESPECTFUL("Conducta irrespetuosa", forMission = false),
    HARASSMENT("Acoso", forMission = false, isHighPriority = true),
    IMPERSONATION("Suplantación", forMission = false),
    DANGEROUS_BEHAVIOR("Comportamiento peligroso", forMission = false, isHighPriority = true),
    USER_OTHER("Otro", forMission = false, isOther = true),
    ;

    companion object {
        /** Motivos del catálogo que corresponden al [target], en el orden en que se muestran. */
        fun forTarget(target: ReportTarget): List<ReportReason> {
            val mission = target is ReportTarget.Mission
            return entries.filter { it.forMission == mission }
        }
    }
}

/**
 * Reporte nuevo que el usuario envía a moderación.
 *
 * @property target Misión o usuario reportado.
 * @property reason Motivo elegido (ya validado como no nulo al enviar).
 * @property details Descripción libre; vacía si no se escribió.
 */
data class NewReport(
    val target: ReportTarget,
    val reason: ReportReason,
    val details: String,
)
