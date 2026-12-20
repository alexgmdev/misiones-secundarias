package com.groovycow.misionessecundarias.ui.missions

import com.groovycow.misionessecundarias.domain.model.MissionError
import org.junit.Assert.assertEquals
import org.junit.Test

class MissionMessagesTest {
    @Test
    fun requiredInputsHaveActionableMessages() {
        assertEquals("Este campo es obligatorio", MissionError.Required.toMessage())
        assertEquals("La ubicación debe estar en Cali", MissionError.LocationMustBeInCali.toMessage())
        assertEquals("Debe haber al menos 2 cupos", MissionError.MinimumParticipants.toMessage())
        assertEquals("La fecha no puede ser anterior a hoy", MissionError.DateInPast.toMessage())
        assertEquals("Selecciona la fecha de inicio", MissionError.DateRequired.toMessage())
        assertEquals("Selecciona la hora de inicio", MissionError.TimeRequired.toMessage())
        assertEquals("Sin conexión. Intenta de nuevo", MissionError.NoConnection.toMessage())
        assertEquals("Debes iniciar sesión para guardar una misión", MissionError.SessionRequired.toMessage())
        assertEquals("Ocurrió un error. Intenta de nuevo", MissionError.ServerError.toMessage())
    }

    @Test
    fun publicationAndEditingExplainPreconditions() {
        assertEquals("Completa los datos obligatorios antes de publicar", MissionError.DraftIncomplete.toMessage())
        assertEquals("Define el punto de encuentro antes de publicar", MissionError.MeetingPointRequired.toMessage())
        assertEquals("Revisa la fecha y hora de inicio antes de publicar", MissionError.InvalidDateTime.toMessage())
        assertEquals("Solo se puede publicar una misión en estado de borrador", MissionError.NotDraft.toMessage())
        assertEquals("La misión debe estar completada para generar el código de verificación", MissionError.MissionNotCompleted.toMessage())
        assertEquals("Escribe el relato de la vivencia de la misión", MissionError.LogbookEntryRequired.toMessage())
        assertEquals("No encontramos la misión", MissionError.NotFound.toMessage())
        assertEquals("Solo puedes editar una misión publicada", MissionError.NotEditable.toMessage())
        assertEquals("No puedes editar una misión con participantes aceptados", MissionError.HasAcceptedParticipants.toMessage())
        assertEquals("Completa título, descripción y requisitos", MissionError.InvalidDetails.toMessage())
        assertEquals("Indica el motivo del cambio de fecha", MissionError.ReasonRequired.toMessage())
        assertEquals("El motivo del cambio es demasiado largo", MissionError.ReasonTooLong.toMessage())
        assertEquals("La nueva fecha debe ser diferente a la actual", MissionError.DateUnchanged.toMessage())
    }

    @Test
    fun missionLifecycleExplainsInvalidTransitions() {
        assertEquals("Solo se puede completar una misión que está en progreso", MissionError.NotCompletable.toMessage())
        assertEquals("El progreso debe llegar al 100 % para completar la misión", MissionError.ProgressIncomplete.toMessage())
        assertEquals("No encontramos la misión", MissionError.MissionNotFound.toMessage())
        assertEquals("Esta misión no se puede iniciar en su estado actual", MissionError.NotStartable.toMessage())
        assertEquals("Aún no es la hora programada de la misión", MissionError.StartTooEarly.toMessage())
        assertEquals("Necesitas al menos un participante aceptado para iniciar", MissionError.NotEnoughParticipants.toMessage())
        assertEquals("Esta misión no se puede cancelar en su estado actual", MissionError.NotCancellable.toMessage())
    }
}
