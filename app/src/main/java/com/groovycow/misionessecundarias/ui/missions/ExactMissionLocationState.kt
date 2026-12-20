package com.groovycow.misionessecundarias.ui.missions

import com.groovycow.misionessecundarias.domain.repository.ExactMissionLocation

sealed interface ExactMissionLocationState {
    data object Loading : ExactMissionLocationState

    data object Unavailable : ExactMissionLocationState

    data object Error : ExactMissionLocationState

    data class Available(val location: ExactMissionLocation) : ExactMissionLocationState
}
