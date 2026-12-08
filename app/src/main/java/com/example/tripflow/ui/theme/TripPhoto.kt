package com.example.tripflow.ui.theme

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun TripPhoto(
    tripId: String,
    path: String?,
    findFile: suspend (String, String) -> File?,
    modifier: Modifier = Modifier,
    maxSide: Int = 1400,
) {
    TripPhoto(rememberTripPhoto(tripId, path, findFile, maxSide), modifier)
}

@Composable
internal fun rememberTripPhoto(
    tripId: String,
    path: String?,
    findFile: suspend (String, String) -> File?,
    maxSide: Int = 1400,
): ImageBitmap? {
    val bitmap by key(tripId, path, maxSide) {
        produceState<ImageBitmap?>(null) {
            if (path != null) {
                value = withContext(Dispatchers.IO) {
                    try {
                        findFile(tripId, path)?.decodeTripPhoto(maxSide)
                    } catch (_: IOException) {
                        null
                    } catch (_: SecurityException) {
                        null
                    }
                }
            }
        }
    }
    return bitmap
}

@Composable
internal fun TripPhoto(bitmap: ImageBitmap?, modifier: Modifier = Modifier) {
    Box(modifier) {
        val image = bitmap
        if (image != null) {
            Image(image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            PhotoPlaceholder(Modifier.fillMaxSize())
        }
    }
}

private fun File.decodeTripPhoto(maxSide: Int): ImageBitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, options)
    if (options.outWidth <= 0 || options.outHeight <= 0) return null
    var sample = 1
    val longest = maxOf(options.outWidth, options.outHeight)
    while (longest / sample > maxSide) sample *= 2
    options.inSampleSize = sample
    options.inJustDecodeBounds = false
    return BitmapFactory.decodeFile(path, options)?.asImageBitmap()
}

@Composable
private fun PhotoPlaceholder(modifier: Modifier) {
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(Forest, Sage)))
        drawCircle(PaleForest.copy(alpha = 0.6f), size.minDimension * 0.12f, Offset(size.width * 0.8f, size.height * 0.28f))
        drawPath(Path().apply {
            moveTo(0f, size.height * 0.74f)
            lineTo(size.width * 0.33f, size.height * 0.28f)
            lineTo(size.width * 0.65f, size.height * 0.76f)
            lineTo(size.width * 0.83f, size.height * 0.49f)
            lineTo(size.width, size.height * 0.72f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }, Color(0xFF173C30))
    }
}
