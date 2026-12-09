package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.AdminValidationException
import com.groovycow.misionessecundarias.domain.model.MetricComparison
import com.groovycow.misionessecundarias.domain.model.OperationalMetricsComparison
import com.groovycow.misionessecundarias.domain.model.OperationalPeriodCounts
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

class CompareOperationalMetricsUseCaseTest {
    private val repository = mockk<AdminRepository>()
    private val useCase = CompareOperationalMetricsUseCase(repository)
    private val december = YearMonth.of(2025, 12)
    private val january = YearMonth.of(2026, 1)

    @Test
    fun usesAAsBaseAndReportsGrowthAndDeclineSeparately() =
        runTest {
            coEvery { repository.getOperationalMetricsComparison(december, january) } returns OperationalPeriodCounts(10, 15, 8, 6)

            val result = useCase(december, january).getOrThrow()

            assertEquals(OperationalMetricsComparison(MetricComparison(10, 15, 50.0), MetricComparison(8, 6, -25.0)), result)
            coVerify(exactly = 1) { repository.getOperationalMetricsComparison(december, january) }
        }

    @Test
    fun preservesTheSelectedOrderWhenPeriodsAreReversed() =
        runTest {
            coEvery { repository.getOperationalMetricsComparison(january, december) } returns OperationalPeriodCounts(10, 5, 5, 10)

            val result = useCase(january, december).getOrThrow()

            assertEquals(MetricComparison(10, 5, -50.0), result.missions)
            assertEquals(MetricComparison(5, 10, 100.0), result.users)
        }

    @Test
    fun equalCountsReturnZeroAndBAtZeroReturnsFullDecrease() =
        runTest {
            coEvery { repository.getOperationalMetricsComparison(december, january) } returns OperationalPeriodCounts(5, 5, 6, 0)

            val result = useCase(december, january).getOrThrow()

            assertEquals(MetricComparison(5, 5, 0.0), result.missions)
            assertEquals(MetricComparison(6, 0, -100.0), result.users)
        }

    @Test
    fun zeroBasePreservesCountsAndHasNoPercentageEvenWhenBothAreZero() =
        runTest {
            coEvery { repository.getOperationalMetricsComparison(december, january) } returns OperationalPeriodCounts(0, 9, 0, 0)

            val result = useCase(december, january).getOrThrow()

            assertEquals(MetricComparison(0, 9, null), result.missions)
            assertEquals(MetricComparison(0, 0, null), result.users)
        }

    @Test
    fun calculatesWithoutOverflowOrLosingSmallDifferencesBetweenLargeCounts() =
        runTest {
            val counts = OperationalPeriodCounts(1, Long.MAX_VALUE, Long.MAX_VALUE - 1, Long.MAX_VALUE)
            coEvery { repository.getOperationalMetricsComparison(december, january) } returns counts

            val result = useCase(december, january).getOrThrow()

            assertTrue(requireNotNull(result.missions.percentageChange).isFinite())
            assertTrue(requireNotNull(result.users.percentageChange) > 0)
        }

    @Test
    fun rejectsAReturnedNegativeCount() =
        runTest {
            coEvery { repository.getOperationalMetricsComparison(december, january) } returnsMany
                listOf(OperationalPeriodCounts(-1, 2, 4, 5), OperationalPeriodCounts(1, 2, 4, -5))

            assertTrue(useCase(december, january).isFailure)
            assertTrue(useCase(december, january).isFailure)
        }

    @Test
    fun preservesTypedServerDenial() =
        runTest {
            val error = AdminValidationException(AdminError.AccessDenied)
            coEvery { repository.getOperationalMetricsComparison(any(), any()) } throws error

            assertSame(error, useCase(december, january).exceptionOrNull())
        }

    @Test
    fun propagatesCancellation() =
        runTest {
            val cancellation = CancellationException()
            coEvery { repository.getOperationalMetricsComparison(any(), any()) } throws cancellation

            assertSame(cancellation, runCatching { useCase(december, january) }.exceptionOrNull())
        }
}
