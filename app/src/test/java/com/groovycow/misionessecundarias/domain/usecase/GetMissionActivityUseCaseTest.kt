package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.AdminValidationException
import com.groovycow.misionessecundarias.domain.model.MissionActivityDay
import com.groovycow.misionessecundarias.domain.repository.AdminRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth
import kotlin.coroutines.cancellation.CancellationException

class GetMissionActivityUseCaseTest {
    private val repository = mockk<AdminRepository>()
    private val useCase = GetMissionActivityUseCase(repository)
    private val month = YearMonth.of(2024, 2)
    private val days = (1..month.lengthOfMonth()).map { MissionActivityDay(month.atDay(it), 0, 0) }

    @Test
    fun acceptsLeapMonthWithIndependentDailySeries() =
        runTest {
            val reported = days.toMutableList()
            reported[0] = reported[0].copy(created = 3)
            reported[28] = reported[28].copy(completed = 2)
            coEvery { repository.getMissionActivity(month) } returns reported

            assertEquals(reported, useCase(month).getOrThrow())
            coVerify(exactly = 1) { repository.getMissionActivity(month) }
        }

    @Test
    fun acceptsCalendarWithAllZeros() =
        runTest {
            coEvery { repository.getMissionActivity(month) } returns days

            assertEquals(days, useCase(month).getOrThrow())
        }

    @Test
    fun rejectsIncompleteDuplicateAndOutOfOrderCalendars() =
        runTest {
            val duplicate = days.dropLast(1) + days.first()
            for (invalid in listOf(emptyList(), days.dropLast(1), duplicate, days.reversed())) {
                coEvery { repository.getMissionActivity(month) } returns invalid

                assertTrue(useCase(month).isFailure)
            }
        }

    @Test
    fun rejectsNegativeCountInEitherSeries() =
        runTest {
            for (invalid in listOf(days.first().copy(created = -1), days.first().copy(completed = -1))) {
                coEvery { repository.getMissionActivity(month) } returns listOf(invalid) + days.drop(1)

                assertTrue(useCase(month).isFailure)
            }
        }

    @Test
    fun preservesServerAccessDenied() =
        runTest {
            val error = AdminValidationException(AdminError.AccessDenied)
            coEvery { repository.getMissionActivity(month) } throws error

            assertSame(error, useCase(month).exceptionOrNull())
        }

    @Test
    fun propagatesCancellation() =
        runTest {
            val cancellation = CancellationException()
            coEvery { repository.getMissionActivity(month) } throws cancellation

            assertSame(cancellation, runCatching { useCase(month) }.exceptionOrNull())
        }
}
