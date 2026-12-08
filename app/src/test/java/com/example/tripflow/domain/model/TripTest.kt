package com.example.tripflow.domain.model

import com.example.tripflow.data.local.DemoTripRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripTest {
    @Test
    fun actionAndNavigationNamesMatchTheArchiveFormat() {
        assertEquals(
            setOf(
                "navigation", "gpx_navigation", "ride_hailing", "website", "nearby_search",
                "document", "phone", "message", "copy_address", "map_point",
            ),
            ActionType.entries.map { it.wireName }.toSet(),
        )
        assertEquals(
            setOf("walking", "cycling", "driving", "transit", "two-wheeler"),
            NavigationMode.entries.map { it.wireName }.toSet(),
        )
    }

    @Test
    fun activitySupportsMissingTimesAndEmptyActions() {
        val activity = TripActivity(id = "pause", title = "Pause", actions = emptyList())

        assertNull(activity.startTime)
        assertNull(activity.endTime)
        assertNull(activity.location)
        assertTrue(activity.actions.isEmpty())
        assertFalse(activity.fixed)
    }

    @Test
    fun localDemoHasUniqueIdsAndAtMostOnePrimaryActionPerActivity() {
        val trip = DemoTripRepository.getActiveTrip()
        val activities = trip.days.flatMap { it.activities }
        val ids = listOf(trip.id) + trip.days.map { it.id } + activities.map { it.id }

        assertTrue(trip.demo)
        assertTrue(activities.isNotEmpty())
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(activities.all { activity -> activity.actions.count { it.primary } <= 1 })
        assertTrue(activities.any { it.actions.isEmpty() })
        assertTrue(activities.any { it.startTime == null && it.endTime == null })
    }
}
