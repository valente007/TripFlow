package com.example.tripflow.ui.nearby

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.tripflow.R
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.ui.theme.TripSpacing
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import kotlinx.coroutines.delay

internal data class NearbyMapPin(val location: TripLocation, val googleId: String? = null)

@Composable
internal fun NearbyGoogleMap(
    origin: TripLocation,
    pins: List<NearbyMapPin>,
    onPinClick: (NearbyMapPin) -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val view = remember(context) { MapView(context).also { it.onCreate(null) } }
    var map by remember(view) { mutableStateOf<GoogleMap?>(null) }
    var loaded by remember(view) { mutableStateOf(false) }
    var takingTime by remember(view) { mutableStateOf(false) }
    val selectPin by rememberUpdatedState(onPinClick)

    DisposableEffect(view, lifecycle) {
        view.getMapAsync { ready ->
            ready.uiSettings.isMapToolbarEnabled = false
            ready.uiSettings.isZoomControlsEnabled = true
            ready.setOnPoiClickListener { }
            ready.setOnMapLoadedCallback { loaded = true }
            map = ready
        }
        var started = false
        var resumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> { view.onStart(); started = true }
                Lifecycle.Event.ON_RESUME -> { view.onResume(); resumed = true }
                Lifecycle.Event.ON_PAUSE -> { view.onPause(); resumed = false }
                Lifecycle.Event.ON_STOP -> { view.onStop(); started = false }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (resumed) view.onPause()
            if (started) view.onStop()
            view.onDestroy()
        }
    }
    LaunchedEffect(view) {
        delay(10_000)
        takingTime = true
    }
    LaunchedEffect(map, origin.latitude, origin.longitude) {
        val center = origin.coordinates() ?: return@LaunchedEffect
        map?.moveCamera(CameraUpdateFactory.newLatLngZoom(center, 13f))
    }
    LaunchedEffect(map, origin, pins) {
        val current = map ?: return@LaunchedEffect
        current.clear()
        origin.coordinates()?.let {
            current.addMarker(MarkerOptions().position(it).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)))
        }
        pins.forEach { pin ->
            pin.location.coordinates()?.let { position ->
                current.addMarker(MarkerOptions().position(position).title(pin.location.name.takeIf(String::isNotBlank)))
                    ?.tag = pin
            }
        }
        current.setOnMarkerClickListener { marker ->
            val pin = marker.tag as? NearbyMapPin
            if (pin != null) selectPin(pin)
            true
        }
    }
    Box(Modifier.fillMaxWidth().height(340.dp).clip(MaterialTheme.shapes.medium)) {
        AndroidView(factory = { view }, modifier = Modifier.matchParentSize())
        if (!loaded) Text(
            stringResource(if (takingTime) R.string.nearby_map_delayed else R.string.nearby_map_loading),
            Modifier.align(Alignment.TopCenter).padding(TripSpacing.small),
        )
    }
}

private fun TripLocation.coordinates(): LatLng? =
    latitude?.let { lat -> longitude?.let { lon -> LatLng(lat, lon) } }
