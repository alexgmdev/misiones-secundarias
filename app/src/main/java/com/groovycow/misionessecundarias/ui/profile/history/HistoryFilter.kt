package com.groovycow.misionessecundarias.ui.profile.history

import com.groovycow.misionessecundarias.domain.model.HistoryRole
import com.groovycow.misionessecundarias.domain.model.MissionHistoryEntry

/** Filtro por rol del "Histórico de Misiones". */
enum class HistoryFilter(val label: String, val emptyText: String) {
    ALL("TODAS", "Aún no tienes misiones en tu historial"),
    PUBLISHED("PUBLIQUÉ", "Todavía no has publicado misiones en tu historial."),
    HELPED("AYUDÉ", "Todavía no has ayudado en misiones de tu historial."),
}

/** Entradas que corresponden al [filter], conservando el orden. */
fun List<MissionHistoryEntry>.filteredBy(filter: HistoryFilter): List<MissionHistoryEntry> =
    when (filter) {
        HistoryFilter.ALL -> this
        HistoryFilter.PUBLISHED -> filter { it.role == HistoryRole.PUBLISHER }
        HistoryFilter.HELPED -> filter { it.role == HistoryRole.SOLVER }
    }

/** Cantidad de entradas que corresponden al [filter]. */
fun List<MissionHistoryEntry>.countFor(filter: HistoryFilter): Int = filteredBy(filter).size
