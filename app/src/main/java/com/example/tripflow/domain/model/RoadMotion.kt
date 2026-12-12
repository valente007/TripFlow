package com.example.tripflow.domain.model

internal class RoadMotion(mode: RoadMode?) {
    private val threshold = when (mode) {
        RoadMode.WALKING -> 12.0
        RoadMode.CYCLING -> 18.0
        RoadMode.MOTORCYCLE, RoadMode.DRIVING -> 26.0
        null -> 18.0
    }

    private data class Fix(val location: TripLocation, val accuracy: Double)
    private var anchor: Fix? = null
    private var candidate: Fix? = null
    private var stationarySince: Long? = null
    private var lastReading: Long? = null
    var paused = false
        private set

    fun interrupt() {
        stationarySince = null
        lastReading = null
        candidate = null
    }

    // True when this fix may advance the route position.
    fun observe(location: TripLocation, accuracy: Float?, now: Long): Boolean {
        if (accuracy == null || accuracy <= 0 || accuracy > 30) return false
        if (lastReading?.let { now - it > 40_000L } == true) interrupt()
        lastReading = now
        val fix = Fix(location, accuracy.toDouble())
        val previous = anchor
        if (previous == null) {
            anchor = fix
            stationarySince = now
            return true
        }
        val distance = previous.location.distanceTo(location) ?: return false
        val minimum = maxOf(threshold, previous.accuracy + fix.accuracy)
        if (distance < minimum) {
            candidate = null
            val since = stationarySince ?: now.also { stationarySince = it }
            if (now - since >= 60_000L) paused = true
            return false
        }
        if (paused) {
            val earlier = candidate
            candidate = fix
            // Require a second fix away from the stop. One noisy fix cannot resume the trip.
            if (earlier == null) return false
        }
        paused = false
        candidate = null
        anchor = fix
        stationarySince = now
        return true
    }
}
