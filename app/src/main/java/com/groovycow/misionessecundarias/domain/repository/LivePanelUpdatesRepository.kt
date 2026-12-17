package com.groovycow.misionessecundarias.domain.repository

import kotlinx.coroutines.flow.Flow

interface LivePanelUpdatesRepository {
    /** Emite al incorporarse al canal de una misión y cuando cambia su panel. */
    fun observe(missionId: String): Flow<Unit>
}
