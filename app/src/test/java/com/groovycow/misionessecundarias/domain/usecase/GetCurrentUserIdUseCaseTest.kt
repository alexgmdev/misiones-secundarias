package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.AuthRepository
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GetCurrentUserIdUseCaseTest {
    private val repository = mockk<AuthRepository>()

    @Test
    fun returnsTheSessionUserId() {
        every { repository.currentUserId() } returns "u1"

        assertEquals("u1", GetCurrentUserIdUseCase(repository)())
    }

    @Test
    fun returnsNullWithoutSession() {
        every { repository.currentUserId() } returns null

        assertNull(GetCurrentUserIdUseCase(repository)())
    }
}
