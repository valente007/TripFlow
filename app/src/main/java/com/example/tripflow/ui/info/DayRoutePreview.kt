package com.example.tripflow.ui.info

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.ProgramEntry
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.integration.location.RoadTrace
import com.example.tripflow.ui.theme.TripOutlinedCard
import com.example.tripflow.ui.theme.TripSpacing
import java.io.File
import kotlin.math.roundToInt
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.tripflow.integration.maps.MapTile
import com.example.tripflow.integration.maps.OpenStreetMapPreviewSource
import com.example.tripflow.integration.maps.PreviewViewport
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val previewMapDispatcher = Dispatchers.IO.limitedParallelism(4)

private data class PreviewLine(val points: List<Pair<Double, Double>>, val dashed: Boolean)
private data class PreviewRoute(val file: String?, val departure: TripLocation?, val destination: TripLocation?)

@Composable
internal fun DayRoutePreview(
    tripId: String,
    title: String,
    routes: List<ProgramEntry>,
    findFile: suspend (String, String) -> File?,
) {
    TripOutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(TripSpacing.medium), verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            RoutePreview(tripId, routes, findFile)
        }
    }
}

@Composable
internal fun RoutePreview(
    tripId: String,
    routes: List<ProgramEntry>,
    findFile: suspend (String, String) -> File?,
) {
    val inputs = routes.map { route ->
        PreviewRoute(
            route.activity.actions.firstOrNull { it.type == ActionType.GPX_NAVIGATION }?.file,
            route.activity.departure,
            route.activity.location,
        )
    }
    val lines by produceState<List<PreviewLine>?>(null, tripId, inputs) {
        value = null
        value = withContext(Dispatchers.IO) {
            inputs.flatMap { input ->
                val trace = input.file?.let { findFile(tripId, it) }?.let(RoadTrace::read)
                if (trace != null) trace.previewSegments().map { PreviewLine(it, false) }
                else {
                    val start = input.departure?.coordinates()
                    val end = input.destination?.coordinates()
                    if (start != null && end != null) listOf(PreviewLine(listOf(start, end), true)) else emptyList()
                }
            }
        }
    }
    val snapshot = lines
    when {
        snapshot == null -> Text(stringResource(R.string.progress_loading))
        snapshot.isEmpty() -> Text(stringResource(R.string.info_route_no_geometry))
        else -> {
            RoutePreviewDrawing(snapshot, 180.dp)
            if (snapshot.any { it.dashed }) Text(stringResource(R.string.info_route_dotted))
        }
    }
}

@Composable
internal fun GpxPreview(tripId: String, path: String?, findFile: suspend (String, String) -> File?) {
    val lines by produceState<List<PreviewLine>?>(null, tripId, path) {
        value = null
        value = withContext(Dispatchers.IO) {
            path?.let { findFile(tripId, it) }?.let(RoadTrace::read)
                ?.previewSegments()?.map { PreviewLine(it, false) }.orEmpty()
        }
    }
    when (val snapshot = lines) {
        null -> Text(stringResource(R.string.progress_loading))
        emptyList<PreviewLine>() -> Text(stringResource(R.string.info_gpx_preview_unavailable))
        else -> RoutePreviewDrawing(snapshot, 120.dp)
    }
}

@Composable
private fun RoutePreviewDrawing(snapshot: List<PreviewLine>, height: androidx.compose.ui.unit.Dp) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current.applicationContext
    val density = LocalDensity.current.density
    val uriHandler = LocalUriHandler.current
    var dimensions by remember { mutableStateOf(IntSize.Zero) }
    var retry by remember(snapshot) { mutableIntStateOf(0) }
    var visible by remember { mutableStateOf(false) }
    val viewport = remember(snapshot, dimensions, density) {
        if (dimensions == IntSize.Zero) null else PreviewViewport(
            snapshot.flatMap { it.points },
            (dimensions.width / density).roundToInt().coerceAtLeast(1),
            (dimensions.height / density).roundToInt().coerceAtLeast(1),
        )
    }
    var images by remember(viewport, retry) { mutableStateOf<Map<MapTile, ImageBitmap>?>(null) }
    LaunchedEffect(viewport, retry, visible) {
        if (viewport == null || !visible || images != null) return@LaunchedEffect
        images = withContext(previewMapDispatcher) {
            val provider = OpenStreetMapPreviewSource.create(context) ?: return@withContext emptyMap()
            viewport.tiles.map { it.tile }.distinct().map { tile ->
                async {
                    ensureActive()
                    tile to provider.load(tile)?.asImageBitmap()
                }
            }.awaitAll().mapNotNull { (tile, image) -> image?.let { tile to it } }.toMap()
        }
    }

    Canvas(
        Modifier.fillMaxWidth().height(height).background(colors.surfaceContainerLow)
            .onSizeChanged { dimensions = it }
            .onVisibilityChanged(minDurationMs = 180, minFractionVisible = 0.25f) { visible = it },
    ) {
        val frame = viewport ?: return@Canvas
        val scale = (frame.scale * density).toFloat()
        clipRect {
            frame.tiles.forEach { placement ->
                val image = images?.get(placement.tile) ?: return@forEach
                val left = ((placement.x.toDouble() / frame.tilesPerSide - frame.left) * scale).roundToInt()
                val top = ((placement.y.toDouble() / frame.tilesPerSide - frame.top) * scale).roundToInt()
                val right = (((placement.x + 1.0) / frame.tilesPerSide - frame.left) * scale).roundToInt()
                val bottom = (((placement.y + 1.0) / frame.tilesPerSide - frame.top) * scale).roundToInt()
                drawImage(image, dstOffset = IntOffset(left, top), dstSize = IntSize(right - left, bottom - top))
            }
        }
        fun project(point: Pair<Double, Double>): Offset {
            val projected = frame.project(point)
            return Offset(
                ((projected.x - frame.left) * scale).toFloat(),
                ((projected.y - frame.top) * scale).toFloat(),
            )
        }
        snapshot.forEach { line ->
            val path = Path()
            line.points.forEachIndexed { index, point ->
                val offset = project(point)
                if (index == 0) path.moveTo(offset.x, offset.y) else path.lineTo(offset.x, offset.y)
            }
            val dash = if (line.dashed) PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())) else null
            drawPath(path, Color.White, style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash))
            drawPath(path, Color(0xFF075C48), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash))
            drawCircle(colors.primary, 4.dp.toPx(), project(line.points.first()))
            drawCircle(colors.tertiary, 4.dp.toPx(), project(line.points.last()))
        }
    }
    val loaded = images
    when {
        loaded == null -> if (visible) Text(stringResource(R.string.info_preview_map_loading))
        else -> {
            if (loaded.isNotEmpty()) {
                TextButton(onClick = { runCatching { uriHandler.openUri("https://www.openstreetmap.org/copyright") } }) {
                    Text("© OpenStreetMap")
                }
            }
            if (loaded.isEmpty() || loaded.size < viewport?.tiles.orEmpty().map { it.tile }.distinct().size) {
                Text(stringResource(R.string.info_preview_map_unavailable))
                TextButton(onClick = { retry++ }) { Text(stringResource(R.string.info_preview_map_retry)) }
            }
        }
    }
}

private fun TripLocation.coordinates(): Pair<Double, Double>? =
    longitude?.let { lon -> latitude?.let { lat -> lon to lat } }
