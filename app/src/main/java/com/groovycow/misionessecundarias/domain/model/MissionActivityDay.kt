package com.groovycow.misionessecundarias.domain.model

import java.time.LocalDate

/** Conteos consolidados de creación y cierre para un día local. */
data class MissionActivityDay(
    val date: LocalDate,
    val created: Long,
    val completed: Long,
)
