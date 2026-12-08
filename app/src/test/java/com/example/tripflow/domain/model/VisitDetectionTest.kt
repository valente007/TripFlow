package com.example.tripflow.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisitDetectionTest {
    @Test
    fun requiresConfirmedArrivalAndDeparture() {
        val visit = VisitDetection()
        listOf(250.0, 90.0, 250.0, 95.0, 100.0, 200.0, 150.0, 200.0).forEach {
            assertFalse(visit.observe(it))
        }
        assertTrue(visit.observe(210.0))
    }

    @Test
    fun entriesNeedCoordinatesAndAnUnfinishedNonRouteStatus() {
        val entry = TripActivity("entry", "Visite", emptyList(), location = TripLocation("Lieu", latitude = 49.0, longitude = 0.0))
        val progress = ActivityProgress("entry", 0)
        assertTrue(ProgramEntry(entry, progress).canRecordVisit)
        assertTrue(ProgramEntry(entry.copy(type = EntryType.WAYPOINT), progress).canRecordVisit)
        assertFalse(ProgramEntry(entry.copy(type = EntryType.ROUTE), progress).canRecordVisit)
        assertFalse(ProgramEntry(entry.copy(location = TripLocation("Adresse")), progress).canRecordVisit)
        assertFalse(ProgramEntry(entry, progress.copy(status = ActivityStatus.SKIPPED)).canRecordVisit)
    }
}
