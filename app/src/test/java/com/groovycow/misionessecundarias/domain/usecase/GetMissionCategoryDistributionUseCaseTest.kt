package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.AdminValidationException
import com.groovycow.misionessecundarias.domain.model.MissionCategoryCount
import com.groovycow.misionessecundarias.domain.model.MissionCategoryDistribution
import com.groovycow.misionessecundarias.domain.model.MissionCategoryShare
import com.groovycow.misionessecundarias.domain.repository.AdminRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

class GetMissionCategoryDistributionUseCaseTest {
    private val repository = mockk<AdminRepository>()
    private val useCase = GetMissionCategoryDistributionUseCase(repository)

    @Test
    fun ordersGroupsAndIncludesUncategorizedMissionsInDenominator() =
        runTest {
            coEvery { repository.getMissionCategoryDistribution() } returns
                MissionCategoryDistribution(10, listOf(MissionCategoryCount(null, 2), MissionCategoryCount("Social", 8)))

            assertEquals(
                listOf(MissionCategoryShare("Social", 8, 0.8), MissionCategoryShare(null, 2, 0.2)),
                useCase().getOrThrow(),
            )
        }

    @Test
    fun equalCountsKeepEqualSharesAndPreserveServerOrder() =
        runTest {
            coEvery { repository.getMissionCategoryDistribution() } returns
                MissionCategoryDistribution(6, listOf(MissionCategoryCount("Ecológica", 3), MissionCategoryCount("Social", 3)))

            val shares = useCase().getOrThrow()

            assertEquals(listOf("Ecológica", "Social"), shares.map { it.category })
            assertEquals(listOf(0.5, 0.5), shares.map { it.share })
        }

    @Test
    fun preservesVerySmallNonzeroShares() =
        runTest {
            coEvery { repository.getMissionCategoryDistribution() } returns
                MissionCategoryDistribution(10_000, listOf(MissionCategoryCount("Social", 9_999), MissionCategoryCount("Otra", 1)))

            assertEquals(0.0001, useCase().getOrThrow().last().share, 0.0000001)
        }

    @Test
    fun emptyDistributionIsSuccessful() =
        runTest {
            coEvery { repository.getMissionCategoryDistribution() } returns MissionCategoryDistribution(0, emptyList())

            assertTrue(useCase().getOrThrow().isEmpty())
        }

    @Test
    fun rejectsNegativeTotalInvalidCountsAndInconsistentTotals() =
        runTest {
            val invalidDistributions =
                listOf(
                    MissionCategoryDistribution(-1, emptyList()),
                    MissionCategoryDistribution(0, listOf(MissionCategoryCount("Social", 0))),
                    MissionCategoryDistribution(0, listOf(MissionCategoryCount("Social", -1))),
                    MissionCategoryDistribution(5, listOf(MissionCategoryCount("Social", 4))),
                    MissionCategoryDistribution(4, listOf(MissionCategoryCount("Social", 5))),
                )
            for (distribution in invalidDistributions) {
                coEvery { repository.getMissionCategoryDistribution() } returns distribution

                assertTrue(useCase().isFailure)
            }
        }

    @Test
    fun rejectsOverflowRatherThanProducingInvalidPercentages() =
        runTest {
            coEvery { repository.getMissionCategoryDistribution() } returns
                MissionCategoryDistribution(
                    Long.MAX_VALUE,
                    listOf(MissionCategoryCount("Social", Long.MAX_VALUE), MissionCategoryCount(null, 1)),
                )

            assertTrue(useCase().exceptionOrNull() is ArithmeticException)
        }

    @Test
    fun preservesTypedAccessDenied() =
        runTest {
            val error = AdminValidationException(AdminError.AccessDenied)
            coEvery { repository.getMissionCategoryDistribution() } throws error

            assertSame(error, useCase().exceptionOrNull())
        }

    @Test
    fun propagatesCancellation() =
        runTest {
            val cancellation = CancellationException()
            coEvery { repository.getMissionCategoryDistribution() } throws cancellation

            assertSame(cancellation, runCatching { useCase() }.exceptionOrNull())
        }
}
