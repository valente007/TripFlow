package com.example.tripflow.domain.model

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal data class NearbyResult(val point: NearbyPoint, val distanceMeters: Double?)

internal const val DEFAULT_NEARBY_RADIUS_METERS = 5_000

internal fun Trip.nearbyResults(
    category: String?,
    origin: TripLocation?,
    radiusMeters: Int? = null,
): List<NearbyResult> =
    nearbyPoints.asSequence()
        .filter { category == null || it.category.equals(category, ignoreCase = true) }
        .map { NearbyResult(it, origin?.distanceTo(it.location)) }
        .filter { radiusMeters == null || it.distanceMeters == null || it.distanceMeters <= radiusMeters }
        .sortedBy { it.distanceMeters ?: Double.POSITIVE_INFINITY }
        .toList()

internal fun TripLocation.distanceTo(other: TripLocation): Double? {
    val fromLat = latitude ?: return null
    val fromLon = longitude ?: return null
    val toLat = other.latitude ?: return null
    val toLon = other.longitude ?: return null
    val latHalf = sin(Math.toRadians(toLat - fromLat) / 2)
    val lonHalf = sin(Math.toRadians(toLon - fromLon) / 2)
    val chord = latHalf * latHalf +
        cos(Math.toRadians(fromLat)) * cos(Math.toRadians(toLat)) * lonHalf * lonHalf
    return 12_742_000 * asin(sqrt(chord.coerceIn(0.0, 1.0)))
}
