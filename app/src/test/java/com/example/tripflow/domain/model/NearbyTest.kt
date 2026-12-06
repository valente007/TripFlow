package com.example.tripflow.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NearbyTest {
    private val far = NearbyPoint("Cafés", TripLocation("Loin", latitude = 0.0, longitude = 1.0))
    private val close = NearbyPoint("Cafés", TripLocation("Près", latitude = 0.0, longitude = 0.001))
    private val shop = NearbyPoint("Commerces", TripLocation("Commerce", latitude = 0.0, longitude = 0.0))
    private val trip = Trip("id", "Voyage", "FR", "Europe/Paris", emptyList(), emptyList(), emptyList(),
        nearbyPoints = listOf(far, close, shop))

    @Test
    fun filtersAndSortsByDistanceFromAChosenPosition() {
        val results = trip.nearbyResults("cafés", TripLocation("Départ", latitude = 0.0, longitude = 0.0))
        assertEquals(listOf(close, far), results.map { it.point })
        assertEquals(111.2, results.first().distanceMeters!!, 0.1)
    }

    @Test
    fun keepsOfflinePlacesAvailableWithoutGpsOrCoordinates() {
        val results = trip.nearbyResults(null, TripLocation("Une ville"))
        assertEquals(listOf(far, close, shop), results.map { it.point })
        results.forEach { assertNull(it.distanceMeters) }
    }
}
