package com.example.tripflow.integration.places

import android.content.Context
import android.content.pm.PackageManager
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.domain.model.distanceTo
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.CircularBounds
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.SearchByTextRequest
import com.google.android.libraries.places.api.net.SearchNearbyRequest
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

internal data class GooglePlacePin(val id: String, val location: TripLocation)

internal interface NearbyPlaceSearch {
    suspend fun search(origin: TripLocation, category: String?, radiusMeters: Int): List<GooglePlacePin>
}

@Suppress("DEPRECATION")
internal fun Context.googleMapsKey(): String? = packageManager.getApplicationInfo(
    packageName, PackageManager.GET_META_DATA,
).metaData?.getString("com.google.android.geo.API_KEY")?.takeIf(String::isNotBlank)

internal fun Context.initializePlaces(key: String) {
    if (!Places.isInitialized()) Places.initializeWithNewPlacesApiEnabled(applicationContext, key)
}

internal class GoogleNearbyPlaceSearch(context: Context, key: String) : NearbyPlaceSearch {
    init { context.initializePlaces(key) }
    private val client = Places.createClient(context.applicationContext)

    override suspend fun search(origin: TripLocation, category: String?, radiusMeters: Int): List<GooglePlacePin> {
        val latitude = origin.latitude ?: return emptyList()
        val longitude = origin.longitude ?: return emptyList()
        val center = LatLng(latitude, longitude)
        val bounds = CircularBounds.newInstance(center, radiusMeters.toDouble())
        val fields = listOf(Place.Field.ID, Place.Field.LOCATION)
        // Keep only identifiers and coordinates from Places on the map in the EEA.
        val places = suspendCancellableCoroutine<List<Place>> { continuation ->
            val source = CancellationTokenSource()
            continuation.invokeOnCancellation { source.cancel() }
            if (category == null) {
                val request = SearchNearbyRequest.builder(bounds, fields)
                    .setCancellationToken(source.token)
                    .setMaxResultCount(15)
                    .build()
                client.searchNearby(request)
                    .addOnSuccessListener { continuation.resume(it.places) }
                    .addOnFailureListener { continuation.resumeWithException(it) }
                    .addOnCanceledListener { continuation.cancel() }
            } else {
                val request = SearchByTextRequest.builder(category, fields)
                    .setLocationBias(bounds)
                    .setCancellationToken(source.token)
                    .setMaxResultCount(15)
                    .build()
                client.searchByText(request)
                    .addOnSuccessListener { continuation.resume(it.places) }
                    .addOnFailureListener { continuation.resumeWithException(it) }
                    .addOnCanceledListener { continuation.cancel() }
            }
        }
        return places.mapNotNull { place ->
            val id = place.id ?: return@mapNotNull null
            val point = place.location ?: return@mapNotNull null
            val location = TripLocation("", latitude = point.latitude, longitude = point.longitude)
            if ((origin.distanceTo(location) ?: return@mapNotNull null) > radiusMeters) return@mapNotNull null
            GooglePlacePin(id, location)
        }
    }
}
