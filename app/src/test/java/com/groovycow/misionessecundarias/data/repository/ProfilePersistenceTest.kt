package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.AvatarId
import com.groovycow.misionessecundarias.domain.model.Gender
import com.groovycow.misionessecundarias.domain.model.ProfileException
import com.groovycow.misionessecundarias.domain.model.ProfileUpdate
import com.groovycow.misionessecundarias.testutil.repositoryTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilePersistenceTest {
    @Test
    fun publicSelectionDoesNotIncludePrivateFields() =
        repositoryTest { client ->
            val repo = ProfileRepositoryImpl(client)
            reply("""[{"id":"u","nickname":"Ana","gender":"femenino","avatar_id":"rio"}]""")
            val profile = repo.getPublicProfile("u")
            assertEquals(Gender.FEMENINO, profile.gender)
            assertEquals(AvatarId.RIO, profile.avatarId)
            checkRequest("GET", "profiles", "id" to "eq.u", "select" to ProfileRepositoryImpl.PUBLIC_COLUMNS.joinToString(","))
        }

    @Test
    fun ownProfileAndAvailabilityUseCorrectIdentity() =
        repositoryTest { client ->
            val repo = ProfileRepositoryImpl(client)
            reply("""[{"profile_completed":true}]""", """[{"id":"owner","profile_completed":true}]""", "false")
            assertTrue(repo.isProfileComplete())
            checkRequest("GET", "profiles", "id" to "eq.owner")
            assertTrue(repo.getMyProfile().isComplete)
            assertFalse(repo.isNicknameAvailable("Ana"))
            checkRequest("POST", "rpc/nickname_disponible")
            assertEquals("Ana", body().jsonObject.getValue("p_nickname").jsonPrimitive.content)
        }

    @Test
    fun profileUpdateClearsDescriptionButKeepsPhotoUnlessReplaced() =
        repositoryTest { client ->
            val repo = ProfileRepositoryImpl(client)
            val update = ProfileUpdate("Ana", Gender.FEMENINO, null, AvatarId.RIO, null)
            reply("", "")
            repo.updateProfile(update)
            checkRequest("PATCH", "profiles", "id" to "eq.owner")
            assertEquals("null", body().jsonObject.getValue("description").toString())
            assertFalse("photo_url" in body().jsonObject)
            repo.updateProfile(update.copy(description = "Hola", photoUrl = "photo.jpg"))
            assertEquals("photo.jpg", body().jsonObject.getValue("photo_url").jsonPrimitive.content)
            assertEquals("Hola", body().jsonObject.getValue("description").jsonPrimitive.content)
        }

    @Test
    fun anonymousProfileReadFailsLocally() =
        repositoryTest(user = null) { client ->
            assertTrue(runCatching { ProfileRepositoryImpl(client).getMyProfile() }.exceptionOrNull() is ProfileException)
            assertTrue(requests.isEmpty())
        }
}
