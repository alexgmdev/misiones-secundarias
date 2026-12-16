package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.AuthError
import com.groovycow.misionessecundarias.domain.model.AuthException
import com.groovycow.misionessecundarias.domain.model.RegistrationData
import com.groovycow.misionessecundarias.domain.model.SessionState
import com.groovycow.misionessecundarias.testutil.repositoryTest
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AuthenticationContractTest {
    @Test
    fun sessionIsReadFromCurrentClient() =
        repositoryTest { client ->
            val repo = AuthRepositoryImpl(client, AuthErrorMapper())
            assertEquals(SessionState.AUTHENTICATED, repo.observeSession().first())
            assertEquals("owner", repo.currentUserId())
            assertNull(repo.currentUserEmail())
            assertTrue(requests.isEmpty())
        }

    @Test
    fun anonymousUserCanCheckAvailability() =
        repositoryTest(user = null) { client ->
            val repo = AuthRepositoryImpl(client, AuthErrorMapper())
            assertNull(repo.currentUserId())
            reply("false")
            assertFalse(repo.isPhoneAvailable("0000000000"))
            checkRequest("POST", "rpc/telefono_disponible")
            assertEquals("0000000000", body().jsonObject.getValue("p_telefono").jsonPrimitive.content)
        }

    @Test
    fun incompletePhoneSessionDoesNotLogIn() =
        repositoryTest(user = null) { client ->
            val repo = AuthRepositoryImpl(client, AuthErrorMapper())
            reply("{}", """{"access_token":"local","refresh_token":null}""")
            repeat(2) {
                val error = runCatching { repo.signInWithPhone("0000000000", "demo") }.exceptionOrNull()
                assertEquals(AuthError.ServerError, (error as AuthException).error)
                assertNull(repo.currentUserId())
                assertEquals("/functions/v1/login-telefono", requests.last().url.encodedPath)
            }
        }

    @Test
    fun registrationIncludesPublicAndPrivateMetadata() =
        repositoryTest(user = null) { client ->
            val repo = AuthRepositoryImpl(client, AuthErrorMapper())
            val data = RegistrationData("Ana", "Prueba", "ana@example.invalid", "0000000000", LocalDate.of(2000, 1, 1), "demo")
            deny("denied")
            assertTrue(runCatching { repo.signUp(data) }.exceptionOrNull() is AuthException)
            assertEquals("/auth/v1/signup", requests.single().url.encodedPath)
            val metadata = body().jsonObject.getValue("data").jsonObject
            assertEquals("Ana", metadata.getValue("first_name").jsonPrimitive.content)
            assertEquals("2000-01-01", metadata.getValue("birth_date").jsonPrimitive.content)
            assertNull(repo.currentUserId())
        }

    @Test
    fun invalidLoginAndExpiredRecoveryHaveDifferentMessages() =
        repositoryTest(user = null) { client ->
            val repo = AuthRepositoryImpl(client, AuthErrorMapper())
            deny("credentials rejected")
            val login = runCatching { repo.signIn("ana@example.invalid", "demo") }.exceptionOrNull()
            assertEquals(AuthError.InvalidCredentials, (login as AuthException).error)
            deny("code rejected")
            val recovery = runCatching { repo.verifyRecoveryCode("ana@example.invalid", "000000") }.exceptionOrNull()
            assertEquals(AuthError.InvalidOrExpiredCode, (recovery as AuthException).error)
            assertNull(repo.currentUserId())
        }
}
