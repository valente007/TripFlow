package com.example.tripflow.domain.model

internal class RouteArrival {
    private var readings = 0

    fun observe(distance: Double?, accuracy: Float?, offset: Double?, length: Double?): Boolean {
        val nearEnd = length == null || (offset != null && offset >= length * 0.8 && length - offset <= 120.0)
        readings = if (distance != null && distance <= 60.0 && accuracy != null && accuracy in 1f..25f && nearEnd) {
            (readings + 1).coerceAtMost(2)
        } else 0
        return readings == 2
    }
}
