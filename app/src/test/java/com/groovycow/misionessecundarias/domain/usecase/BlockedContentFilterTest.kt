package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionForumQuestion
import com.groovycow.misionessecundarias.domain.model.MissionForumReply
import com.groovycow.misionessecundarias.domain.repository.MissionForumReplyRepository
import com.groovycow.misionessecundarias.domain.repository.MissionForumRepository
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import com.groovycow.misionessecundarias.domain.repository.UserBlockRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** HU-100: el contenido de las personas bloqueadas deja de mostrarse. */
class BlockedContentFilterTest {
    private val blocks =
        mockk<UserBlockRepository> {
            coEvery { getBlockedUserIds() } returns Result.success(setOf("blocked"))
        }

    private fun mission(publisherId: String) =
        Mission(
            id = publisherId,
            publisherId = publisherId,
            title = "Test",
            description = "Desc",
            category = null,
            requirements = null,
            modality = "campo",
            dateTime = "2026-12-20",
            location = null,
            maxParticipants = 2,
            status = "Publicada",
            publisherProfile = null,
        )

    private fun question(authorId: String) =
        MissionForumQuestion(authorId, "m1", authorId, "Título", "Contenido largo", "2026-12-16", "2026-12-16")

    private fun reply(authorId: String) = MissionForumReply(authorId, "q1", authorId, "Hola", "2026-12-16")

    @Test
    fun missionsOfBlockedPublishersAreHidden() =
        runTest {
            val repository =
                mockk<MissionRepository> { coEvery { getPublishedMissions() } returns listOf(mission("blocked"), mission("ok")) }

            val result = GetMissionsUseCase(repository, blocks)()

            assertEquals(listOf("ok"), result.getOrThrow().map { it.publisherId })
        }

    @Test
    fun forumQuestionsOfBlockedAuthorsAreHidden() =
        runTest {
            val repository =
                mockk<MissionForumRepository> { coEvery { getQuestions("m1") } returns listOf(question("blocked"), question("ok")) }

            val result = GetMissionForumQuestionsUseCase(repository, blocks)("m1")

            assertEquals(listOf("ok"), result.map { it.authorId })
        }

    @Test
    fun forumRepliesOfBlockedAuthorsAreHidden() =
        runTest {
            val repository =
                mockk<MissionForumReplyRepository> { coEvery { getReplies("q1") } returns listOf(reply("blocked"), reply("ok")) }

            val result = GetMissionForumRepliesUseCase(repository, blocks)("q1")

            assertEquals(listOf("ok"), result.map { it.authorId })
        }

    @Test
    fun contentStaysVisibleWhenTheBlockListCannotBeRead() =
        runTest {
            val failing = mockk<UserBlockRepository> { coEvery { getBlockedUserIds() } returns Result.failure(Exception("sin tabla")) }
            val repository = mockk<MissionRepository> { coEvery { getPublishedMissions() } returns listOf(mission("blocked")) }

            val result = GetMissionsUseCase(repository, failing)()

            assertEquals(1, result.getOrThrow().size)
        }
}
