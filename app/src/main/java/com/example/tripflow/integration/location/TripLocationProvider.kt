package com.example.tripflow.integration.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.example.tripflow.domain.model.TripLocation
import kotlin.coroutines.resume
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

internal sealed interface PositionResult {
    data class Found(
        val location: TripLocation,
        val accuracyMeters: Float? = null,
        val fixTimeNanos: Long? = null,
    ) : PositionResult
    data object PermissionDenied : PositionResult
    data object Disabled : PositionResult
    data object Unavailable : PositionResult
}

internal interface TripLocationProvider {
    suspend fun currentPosition(): PositionResult
}

internal class AndroidTripLocationProvider(
    private val context: Context,
    private val requireAccurateFix: Boolean = false,
) : TripLocationProvider {
    private val manager = context.getSystemService(LocationManager::class.java)

    @SuppressLint("MissingPermission")
    override suspend fun currentPosition(): PositionResult {
        val precise = hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)
        if (!precise && (requireAccurateFix || !hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION))) {
            return PositionResult.PermissionDenied
        }
        val service = manager ?: return PositionResult.Unavailable
        if (!LocationManagerCompat.isLocationEnabled(service)) return PositionResult.Disabled

        val providers = buildList {
            add("fused")
            add(LocationManager.NETWORK_PROVIDER)
            if (precise) add(LocationManager.GPS_PROVIDER)
        }.filter { it in service.allProviders && service.isProviderEnabled(it) }
        if (providers.isEmpty()) return PositionResult.Unavailable

        return try {
            withTimeoutOrNull(12_000) {
                coroutineScope {
                    val results = Channel<PositionResult.Found?>(providers.size)
                    val requests = providers.map { provider ->
                        launch { results.send(request(service, provider)) }
                    }
                    try {
                        repeat(providers.size) {
                            results.receive()?.let { return@coroutineScope it }
                        }
                        PositionResult.Unavailable
                    } finally {
                        requests.forEach { it.cancel() }
                    }
                }
            } ?: PositionResult.Unavailable
        } catch (_: SecurityException) {
            PositionResult.PermissionDenied
        }
    }

    private fun hasPermission(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private suspend fun request(service: LocationManager, provider: String): PositionResult.Found? =
        suspendCancellableCoroutine { continuation ->
            val cancellation = CancellationSignal()
            continuation.invokeOnCancellation { cancellation.cancel() }
            try {
                LocationManagerCompat.getCurrentLocation(
                    service, provider, cancellation, ContextCompat.getMainExecutor(context),
                ) { location ->
                    continuation.resume(location?.takeIf {
                        !requireAccurateFix || (it.hasAccuracy() && it.accuracy <= 75f)
                    }?.let {
                        PositionResult.Found(
                            TripLocation(name = "", latitude = it.latitude, longitude = it.longitude),
                            it.accuracy.takeIf { _ -> it.hasAccuracy() },
                            it.elapsedRealtimeNanos,
                        )
                    })
                }
            } catch (_: IllegalArgumentException) {
                continuation.resume(null)
            }
        }
}
