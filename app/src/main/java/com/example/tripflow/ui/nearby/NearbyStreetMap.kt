package com.example.tripflow.ui.nearby

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.integration.maps.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val mapRequests = Dispatchers.IO.limitedParallelism(4)

@Composable
internal fun NearbyStreetMap(position: TripLocation?, locating: Boolean, locate: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val density = LocalDensity.current.density
    val uriHandler = LocalUriHandler.current
    val positionPoint = remember(position) {
        val lon = position?.longitude
        val lat = position?.latitude
        if (lon == null || lat == null) null else MapPoint.fromCoordinates(lon, lat)
    }
    var center by remember { mutableStateOf(MapPoint(0.5, 0.5)) }
    var zoom by remember { mutableIntStateOf(0) }
    var seenPosition by remember { mutableStateOf(false) }
    var dimensions by remember { mutableStateOf(IntSize.Zero) }
    var dragging by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }

    fun recenter(point: MapPoint) {
        center = point
        zoom = 15
    }

    LaunchedEffect(positionPoint) {
        if (positionPoint != null && !seenPosition) {
            seenPosition = true
            recenter(positionPoint)
        }
    }

    val scale = 256f * (1 shl zoom) * density
    val frame = remember(center, dimensions, scale, zoom) {
        StreetViewport(center, dimensions.width / (2.0 * scale), dimensions.height / (2.0 * scale), zoom)
    }
    val requested = remember(frame) { frame.tiles.map { it.tile }.distinct() }
    var images by remember { mutableStateOf<Map<MapTile, ImageBitmap>>(emptyMap()) }
    var missing by remember { mutableStateOf(false) }
    LaunchedEffect(requested, dragging, retry) {
        if (dragging || requested.isEmpty()) return@LaunchedEffect
        val cached = images.filterKeys { it in requested }
        if (cached.size == requested.size) {
            missing = false
            return@LaunchedEffect
        }
        delay(150)
        val newImages = withContext(mapRequests) {
            val provider = OpenStreetMapPreviewSource.create(context) ?: return@withContext emptyMap()
            (requested - cached.keys).map { tile ->
                async { tile to provider.load(tile)?.asImageBitmap() }
            }.awaitAll().mapNotNull { (tile, image) -> image?.let { tile to it } }.toMap()
        }
        images = (images.entries.toList().takeLast(48).associate { it.toPair() } + cached + newImages)
        missing = cached.size + newImages.size < requested.size
    }

    val mapLabel = stringResource(R.string.nearby_street_map)
    val mapBackground = MaterialTheme.colorScheme.surfaceContainerHighest
    Column {
        Box(Modifier.fillMaxWidth().height(270.dp).clip(RoundedCornerShape(12.dp))) {
            Canvas(
                Modifier.matchParentSize().background(mapBackground)
                    .onSizeChanged { dimensions = it }
                    .semantics { contentDescription = mapLabel }
                    .pointerInput(scale) {
                        detectDragGestures(
                            onDragStart = { dragging = true },
                            onDragCancel = { dragging = false },
                            onDragEnd = { dragging = false },
                        ) { change, delta ->
                            change.consume()
                            center = center.moved(-delta.x / scale, -delta.y / scale)
                        }
                    },
            ) {
                frame.tiles.forEach { placement ->
                    val image = images[placement.tile] ?: return@forEach
                    val left = ((placement.x.toDouble() / frame.tilesPerSide - frame.left) * scale).roundToInt()
                    val top = ((placement.y.toDouble() / frame.tilesPerSide - frame.top) * scale).roundToInt()
                    val right = (((placement.x + 1.0) / frame.tilesPerSide - frame.left) * scale).roundToInt()
                    val bottom = (((placement.y + 1.0) / frame.tilesPerSide - frame.top) * scale).roundToInt()
                    drawImage(image, dstOffset = IntOffset(left, top), dstSize = IntSize(right - left, bottom - top))
                }

                positionPoint?.let {
                    val point = Offset(
                        (size.width / 2 + frame.horizontalDistance(it) * scale).toFloat(),
                        (size.height / 2 + (it.y - center.y) * scale).toFloat(),
                    )
                    drawCircle(Color.White, 9.dp.toPx(), point)
                    drawCircle(Color(0xFF176AC0), 6.dp.toPx(), point)
                }
            }

            Column(Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                FilledTonalIconButton(enabled = zoom < 18, onClick = { zoom++ }) {
                    val label = stringResource(R.string.nearby_map_zoom_in)
                    Text("+", Modifier.semantics { contentDescription = label }, style = MaterialTheme.typography.titleLarge)
                }
                FilledTonalIconButton(enabled = zoom > 0, onClick = { zoom-- }) {
                    val label = stringResource(R.string.nearby_map_zoom_out)
                    Text("−", Modifier.semantics { contentDescription = label }, style = MaterialTheme.typography.titleLarge)
                }
                FilledTonalIconButton(enabled = !locating, onClick = {
                    positionPoint?.let(::recenter) ?: locate()
                }) {
                    Icon(painterResource(R.drawable.ic_nearby_gps), stringResource(R.string.nearby_map_recenter))
                }
            }

            Surface(Modifier.align(Alignment.BottomStart), shape = RoundedCornerShape(topEnd = 8.dp)) {
                TextButton(onClick = { runCatching { uriHandler.openUri("https://www.openstreetmap.org/copyright") } }) {
                    Text("© OpenStreetMap")
                }
            }
        }
        if (missing) {
            TextButton(onClick = { retry++ }) { Text(stringResource(R.string.info_preview_map_retry)) }
        }
    }
}
