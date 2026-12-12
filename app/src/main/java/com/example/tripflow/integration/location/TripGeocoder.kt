package com.example.tripflow.integration.location

import android.content.Context
import android.location.Geocoder
import com.example.tripflow.domain.model.TripLocation
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal interface TripGeocoder {
    suspend fun addressOf(location: TripLocation): String?
    suspend fun locate(address: String): TripLocation?
}

@Suppress("DEPRECATION")
internal class AndroidTripGeocoder(context: Context) : TripGeocoder {
    private val geocoder = Geocoder(context.applicationContext)

    override suspend fun addressOf(location: TripLocation): String? {
        val latitude = location.latitude ?: return null
        val longitude = location.longitude ?: return null
        return lookup { geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()?.getAddressLine(0) }
    }

    override suspend fun locate(address: String): TripLocation? = lookup {
        geocoder.getFromLocationName(address, 1)?.firstOrNull()?.let { result ->
            if (result.hasLatitude() && result.hasLongitude()) {
                TripLocation(
                    name = address,
                    address = result.getAddressLine(0) ?: address,
                    latitude = result.latitude,
                    longitude = result.longitude,
                )
            } else null
        }
    }

    private suspend fun <T> lookup(query: () -> T?): T? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        try {
            query()
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }
}
