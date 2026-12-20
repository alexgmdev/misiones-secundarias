package com.groovycow.misionessecundarias.ui.profile

import com.groovycow.misionessecundarias.domain.model.AvatarId
import com.groovycow.misionessecundarias.domain.model.Gender
import com.groovycow.misionessecundarias.domain.model.ProfileError
import com.groovycow.misionessecundarias.domain.validation.FieldError
import com.groovycow.misionessecundarias.domain.validation.ProfileField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileMessagesTest {
    @Test
    fun genderLabels() {
        assertEquals("Femenino", ProfileMessages.genderLabel(Gender.FEMENINO))
        assertEquals("Masculino", ProfileMessages.genderLabel(Gender.MASCULINO))
        assertEquals("Prefiero no decir", ProfileMessages.genderLabel(Gender.PREFIERO_NO_DECIR))
    }

    @Test
    fun avatarLabels() {
        assertEquals("Avatar bosque", ProfileMessages.avatarLabel(AvatarId.BOSQUE))
        assertEquals("Avatar río", ProfileMessages.avatarLabel(AvatarId.RIO))
        assertEquals("Avatar sol", ProfileMessages.avatarLabel(AvatarId.SOL))
        assertEquals("Avatar tierra", ProfileMessages.avatarLabel(AvatarId.TIERRA))
        assertEquals("Avatar estrella", ProfileMessages.avatarLabel(AvatarId.ESTRELLA))
        assertEquals("Avatar flor", ProfileMessages.avatarLabel(AvatarId.FLOR))
        assertEquals("Avatar corazón", ProfileMessages.avatarLabel(AvatarId.CORAZON))
        assertEquals("Avatar brújula", ProfileMessages.avatarLabel(AvatarId.BRUJULA))
    }

    @Test
    fun profileErrors() {
        assertEquals("El nickname ya está en uso", ProfileMessages.error(ProfileError.NicknameTaken))
        assertEquals("Formato no soportado. Usa JPG o PNG", ProfileMessages.error(ProfileError.UnsupportedPhotoFormat))
        assertEquals("La foto supera 2 MB", ProfileMessages.error(ProfileError.PhotoTooLarge))
        assertEquals("Sin conexión. Intenta de nuevo", ProfileMessages.error(ProfileError.NoConnection))
        assertEquals("Ocurrió un error. Intenta de nuevo", ProfileMessages.error(ProfileError.ServerError))
    }

    @Test
    fun fieldMessagesExplainWhatToCorrect() {
        val messages = ProfileMessages
        assertEquals("Selecciona tu género", messages.fieldError(ProfileField.Gender, FieldError.SelectionRequired))
        assertEquals("Elige un avatar", messages.fieldError(ProfileField.Avatar, FieldError.SelectionRequired))
        assertEquals("Agrega una foto de perfil", messages.fieldError(ProfileField.Photo, FieldError.SelectionRequired))
        assertEquals("Máximo 280 caracteres", messages.fieldError(ProfileField.Description, FieldError.DescriptionTooLong))
        assertEquals("Este campo es obligatorio", messages.fieldError(ProfileField.Nickname, FieldError.Required))
        assertTrue(messages.fieldError(ProfileField.Nickname, FieldError.NicknameLength).contains("3 y 20"))
        assertTrue(messages.fieldError(ProfileField.Nickname, FieldError.NicknameInvalidChars).contains("guion bajo"))
        assertEquals(messages.error(ProfileError.ServerError), messages.error(ProfileError.SessionRequired))
    }
}
