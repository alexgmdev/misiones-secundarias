package com.groovycow.misionessecundarias.ui.notifications

import com.groovycow.misionessecundarias.domain.model.UserNotification
import com.groovycow.misionessecundarias.domain.repository.UserNotificationRepository
import com.groovycow.misionessecundarias.domain.usecase.GetMyNotificationsUseCase
import com.groovycow.misionessecundarias.domain.usecase.MarkNotificationReadUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class NotificationsBehaviorTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repo = mockk<UserNotificationRepository>()
    private val vm = NotificationsViewModel(GetMyNotificationsUseCase(repo), MarkNotificationReadUseCase(repo))
    private val notice = UserNotification("n", "Aviso", "Mensaje", "2026")

    @Test
    fun onlySelectedUnreadNoticeChangesOnSuccess() {
        vm.markAsRead(notice)
        coEvery { repo.getMyNotifications() } returns listOf(notice, notice.copy(id = "other"))
        coEvery { repo.markAsRead("n") } returns Unit
        vm.load()
        vm.markAsRead(notice)
        val list = (vm.uiState.value as NotificationsUiState.Success).notifications
        assertNotNull(list.first().readAt)
        assertNull(list.last().readAt)
        vm.markAsRead(list.first())
        coVerify(exactly = 1) { repo.markAsRead("n") }
    }

    @Test
    fun loadCanRetryAndFailedReadKeepsNoticeUnread() {
        coEvery { repo.getMyNotifications() } throws IOException()
        vm.load()
        assertEquals(NotificationsUiState.Error, vm.uiState.value)
        coEvery { repo.getMyNotifications() } returns listOf(notice)
        coEvery { repo.markAsRead("n") } throws IOException()
        vm.load()
        vm.markAsRead(notice)
        assertEquals(NotificationsUiState.Success(listOf(notice)), vm.uiState.value)
    }
}
