package com.groovycow.misionessecundarias.ui.missions.live

import androidx.lifecycle.ViewModel
import com.groovycow.misionessecundarias.domain.model.ParticipantAlert
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Notificación emergente de las alertas que llegan mientras se administra la misión (HU-061). */
class AlertPopupViewModel : ViewModel() {
    private val _popup = MutableStateFlow<ParticipantAlert?>(null)

    /** Alerta nueva pendiente de cerrar, o null si no hay ninguna. */
    val popup: StateFlow<ParticipantAlert?> = _popup.asStateFlow()

    private var missionId: String? = null
    private val seenKeys = mutableSetOf<String>()

    /**
     * Revisa [alerts], ordenadas de la más nueva a la más antigua.
     *
     * Las que ya existían la primera vez que se consulta una misión no se anuncian.
     */
    fun update(
        missionId: String,
        alerts: List<ParticipantAlert>,
    ) {
        if (missionId != this.missionId) {
            this.missionId = missionId
            seenKeys.clear()
            _popup.value = null
        } else {
            alerts.firstOrNull { it.key !in seenKeys }?.let { _popup.value = it }
        }
        seenKeys.addAll(alerts.map { it.key })
    }

    /** Cierra la notificación visible. */
    fun dismiss() {
        _popup.value = null
    }
}
