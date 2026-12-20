package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.AdminTimePeriod
import com.groovycow.misionessecundarias.domain.model.AdminValidationException
import com.groovycow.misionessecundarias.domain.model.MissionActivityDay
import com.groovycow.misionessecundarias.domain.model.MissionCategoryCount
import com.groovycow.misionessecundarias.domain.model.OperationalPeriodCounts
import com.groovycow.misionessecundarias.testutil.repositoryTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class AdminMetricsContractTest {
    @Test
    fun roleDefaultsToUserForMissingOrNullProfiles() =
        repositoryTest { client ->
            val repo = AdminRepositoryImpl(client)
            reply("[]", """[{"role":null}]""", """[{"role":"moderator"}]""")
            assertEquals("user", repo.getUserRole())
            assertEquals("user", repo.getUserRole())
            assertEquals("moderator", repo.getUserRole())
            checkRequest("GET", "profiles", "id" to "eq.owner")
        }

    @Test
    fun activityUsesFirstOfMonthAndPreservesDayCounts() =
        repositoryTest { client ->
            reply("""[{"activity_date":"2024-02-29","created_count":4,"completed_count":2}]""")
            val days = AdminRepositoryImpl(client).getMissionActivity(YearMonth.of(2024, 2))
            assertEquals(MissionActivityDay(LocalDate.of(2024, 2, 29), 4, 2), days.single())
            checkRequest("POST", "rpc/get_mission_activity_by_day")
            assertEquals("2024-02-01", body().jsonObject.getValue("p_month_start").jsonPrimitive.content)
        }

    @Test
    fun categoryDistributionKeepsUncategorizedMissions() =
        repositoryTest { client ->
            reply("""{"total_missions":5,"categories":[{"category":"Arte","mission_count":3},{"category":null,"mission_count":2}]}""")
            val result = AdminRepositoryImpl(client).getMissionCategoryDistribution()
            assertEquals(5L, result.total)
            assertEquals(listOf(MissionCategoryCount("Arte", 3), MissionCategoryCount(null, 2)), result.categories)
        }

    @Test
    fun comparisonPreservesOrderAcrossYears() =
        repositoryTest { client ->
            reply("""{"missions_a":9,"missions_b":2,"users_a":3,"users_b":0}""")
            val result = AdminRepositoryImpl(client).getOperationalMetricsComparison(YearMonth.of(2025, 12), YearMonth.of(2026, 1))
            assertEquals(OperationalPeriodCounts(9, 2, 3, 0), result)
            checkRequest("POST", "rpc/get_operational_metrics_comparison")
            assertEquals("2025-12-01", body().jsonObject.getValue("p_period_a").jsonPrimitive.content)
            assertEquals("2026-01-01", body().jsonObject.getValue("p_period_b").jsonPrimitive.content)
        }

    @Test
    fun forbiddenMetricsDoNotBecomeEmptyResults() =
        repositoryTest { client ->
            deny("access denied")
            val failure = runCatching { AdminRepositoryImpl(client).getMissionCategoryDistribution() }.exceptionOrNull()
            assertEquals(AdminError.AccessDenied, (failure as AdminValidationException).error)
        }

    @Test
    fun noSessionStopsBeforeRpc() =
        repositoryTest(user = null) { client ->
            val failure = runCatching { AdminRepositoryImpl(client).getMissionActivity(YearMonth.of(2026, 1)) }.exceptionOrNull()
            assertEquals(AdminError.SessionRequired, (failure as AdminValidationException).error)
            assertTrue(requests.isEmpty())
        }

    @Test
    fun statusCountsExcludeDraftsAndPrioritizeOpenReports() =
        repositoryTest { client ->
            val missions = listOf("Borrador", "Publicada", "Asignada", "En progreso", "Suspendida", "Completada")
            val reports =
                listOf(
                    report("1", "Media", "Pendiente"),
                    report("2", "Alta", "En revisión"),
                    report("3", "Alta", "Resuelto"),
                    report("4", "Baja", "Pendiente"),
                    report("5", "Alta", "Pendiente"),
                )
            reply(
                """[{"id":"u"}]""",
                missions.joinToString(prefix = "[", postfix = "]") { """{"id":"$it","status":"$it"}""" },
                reports.joinToString(prefix = "[", postfix = "]"),
            )
            val result = AdminRepositoryImpl(client).getOperationalMetrics(AdminTimePeriod.ALL, "Arte")
            assertEquals(1, result.totalUsers)
            assertEquals(1, result.publishedMissions)
            assertEquals(3, result.activeMissions)
            assertEquals(1, result.suspendedMissions)
            assertEquals(1, result.completedMissions)
            assertEquals(4, result.pendingReports)
            assertEquals(5, result.statusDistribution.sumOf { it.count })
            assertEquals(listOf("5", "2", "1"), result.priorityReports.map { it.id })
            assertEquals("eq.Arte", requests[1].url.parameters["category"])
            assertNull(requests.first().url.parameters["category"])
        }

    @Test
    fun timeFiltersRejectMissingAndOldDates() =
        repositoryTest { client ->
            val repo = AdminRepositoryImpl(client)
            listOf(AdminTimePeriod.TODAY, AdminTimePeriod.WEEK, AdminTimePeriod.MONTH).forEach { period ->
                reply(
                    "[]",
                    """[{"id":"a","created_at":"2000-01-01","status":"Publicada"},
                        {"id":"b","status":"Asignada"},{"id":"c","created_at":"2999-01-01","status":"Publicada"}]""",
                    "[]",
                )
                val result = repo.getOperationalMetrics(period, null)
                assertEquals(1, result.activeMissions)
                assertTrue(result.priorityReports.isEmpty())
            }
        }

    private fun report(
        id: String,
        priority: String,
        status: String,
    ) = """{"id":"$id","reporter_id":"r","target_type":"Usuario","target_id":"u","reason":"Acoso",
            "priority":"$priority","status":"$status","created_at":"2026-01-0$id"}"""
}
