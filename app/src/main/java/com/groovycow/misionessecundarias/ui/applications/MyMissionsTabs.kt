package com.groovycow.misionessecundarias.ui.applications

import com.groovycow.misionessecundarias.domain.model.MyApplication

/** Pestañas de la pantalla "Mis misiones". */
enum class MyMissionsTab(val label: String, val guide: String) {
    ACTIVE("ACTIVAS", "Estas son las misiones en las que ya eres parte del equipo."),
    WAITING("EN ESPERA", "Aquí esperas la respuesta del publicador. ¡Paciencia, aventurero!"),
    HISTORY("HISTORIAL", "Tus misiones terminadas: valida tu participación y califica al publicador."),
}

/** Tipo de tarjeta que se dibuja para una postulación. */
enum class MyMissionCardKind { IN_PROGRESS, ASSIGNED, WAITING, DONE, CLOSED }

/** Pestaña en la que se muestra la postulación. */
fun MyApplication.myMissionsTab(): MyMissionsTab =
    when {
        status == "Aceptado" && mission.status != "Completada" -> MyMissionsTab.ACTIVE
        status == "Postulado" -> MyMissionsTab.WAITING
        else -> MyMissionsTab.HISTORY
    }

/** Tipo de tarjeta de la postulación. */
fun MyApplication.myMissionCardKind(): MyMissionCardKind =
    when {
        status == "Aceptado" && mission.status == "Completada" -> MyMissionCardKind.DONE
        status == "Aceptado" && mission.status == "En progreso" -> MyMissionCardKind.IN_PROGRESS
        status == "Aceptado" -> MyMissionCardKind.ASSIGNED
        status == "Postulado" -> MyMissionCardKind.WAITING
        else -> MyMissionCardKind.CLOSED
    }

/** Agrupa las postulaciones por pestaña; todas las pestañas están presentes. */
fun List<MyApplication>.groupByMyMissionsTab(): Map<MyMissionsTab, List<MyApplication>> {
    val grouped = groupBy { it.myMissionsTab() }
    return MyMissionsTab.entries.associateWith { grouped[it].orEmpty() }
}
