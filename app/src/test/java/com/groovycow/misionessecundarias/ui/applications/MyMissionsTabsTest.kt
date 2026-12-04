package com.groovycow.misionessecundarias.ui.applications

import com.groovycow.misionessecundarias.domain.model.AppliedMission
import com.groovycow.misionessecundarias.domain.model.MyApplication
import org.junit.Assert.assertEquals
import org.junit.Test

class MyMissionsTabsTest {
    private fun application(
        status: String,
        missionStatus: String,
    ) = MyApplication(
        id = "a1",
        missionId = "m1",
        status = status,
        appliedAt = "2026-01-01T10:00:00Z",
        mission = AppliedMission(id = "m1", title = "Misión", status = missionStatus),
    )

    @Test
    fun acceptedOnNotCompletedMissionIsActive() {
        listOf("Publicada", "Asignada", "En progreso").forEach {
            assertEquals(MyMissionsTab.ACTIVE, application("Aceptado", it).myMissionsTab())
        }
    }

    @Test
    fun postulatedIsWaiting() {
        assertEquals(MyMissionsTab.WAITING, application("Postulado", "Publicada").myMissionsTab())
    }

    @Test
    fun everythingElseIsHistory() {
        assertEquals(MyMissionsTab.HISTORY, application("Aceptado", "Completada").myMissionsTab())
        assertEquals(MyMissionsTab.HISTORY, application("Rechazado", "Publicada").myMissionsTab())
        assertEquals(MyMissionsTab.HISTORY, application("Abandonado", "En progreso").myMissionsTab())
        assertEquals(MyMissionsTab.HISTORY, application("Cancelada por moderación", "Publicada").myMissionsTab())
        assertEquals(MyMissionsTab.HISTORY, application("Desconocido", "Publicada").myMissionsTab())
    }

    @Test
    fun cardKindFollowsStatusAndMissionStatus() {
        assertEquals(MyMissionCardKind.IN_PROGRESS, application("Aceptado", "En progreso").myMissionCardKind())
        assertEquals(MyMissionCardKind.ASSIGNED, application("Aceptado", "Asignada").myMissionCardKind())
        assertEquals(MyMissionCardKind.WAITING, application("Postulado", "Publicada").myMissionCardKind())
        assertEquals(MyMissionCardKind.DONE, application("Aceptado", "Completada").myMissionCardKind())
        assertEquals(MyMissionCardKind.CLOSED, application("Rechazado", "Publicada").myMissionCardKind())
        assertEquals(MyMissionCardKind.CLOSED, application("Abandonado", "En progreso").myMissionCardKind())
    }

    @Test
    fun groupingCountsByTab() {
        val list =
            listOf(
                application("Aceptado", "Asignada"),
                application("Postulado", "Publicada"),
                application("Rechazado", "Publicada"),
            )
        val grouped = list.groupByMyMissionsTab()
        assertEquals(1, grouped.getValue(MyMissionsTab.ACTIVE).size)
        assertEquals(1, grouped.getValue(MyMissionsTab.WAITING).size)
        assertEquals(1, grouped.getValue(MyMissionsTab.HISTORY).size)
        assertEquals(0, emptyList<MyApplication>().groupByMyMissionsTab().getValue(MyMissionsTab.ACTIVE).size)
    }
}
