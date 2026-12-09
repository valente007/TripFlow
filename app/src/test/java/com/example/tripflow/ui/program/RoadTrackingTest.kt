package com.example.tripflow.ui.program

import org.junit.Assert.assertEquals
import org.junit.Test

class RoadTrackingTest {
    @Test
    fun keepsFrequentFixesNearADetectionOrAfterLosingThePosition() {
        assertEquals(3_000L, positionDelayMillis(hasFix = true, distanceToNextDetectionMeters = 1_500.0))
        assertEquals(3_000L, positionDelayMillis(hasFix = true, distanceToNextDetectionMeters = -50.0))
        assertEquals(3_000L, positionDelayMillis(hasFix = false, distanceToNextDetectionMeters = Double.POSITIVE_INFINITY))
    }

    @Test
    fun spacesFixesWhenFarFromAnyDetection() {
        assertEquals(12_000L, positionDelayMillis(hasFix = true, distanceToNextDetectionMeters = 1_501.0))
        assertEquals(12_000L, positionDelayMillis(hasFix = true, distanceToNextDetectionMeters = Double.POSITIVE_INFINITY))
    }
}
