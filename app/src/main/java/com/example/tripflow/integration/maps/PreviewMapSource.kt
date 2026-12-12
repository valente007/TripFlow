package com.example.tripflow.integration.maps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.http.HttpResponseCache
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

internal data class MapTile(val zoom: Int, val x: Int, val y: Int)

internal interface PreviewMapSource {
    fun load(tile: MapTile): Bitmap?
}

internal object OpenStreetMapPreviewSource {
    @Synchronized
    fun create(context: Context): PreviewMapSource? {
        // Use the platform HTTP cache for freshness and conditional requests.
        if (HttpResponseCache.getInstalled() == null) {
            val cache = File(context.cacheDir, "preview-map-http")
            runCatching { HttpResponseCache.install(cache, 24L * 1024 * 1024) }.getOrNull()
                ?: return null
        }
        return PreviewMapSourceImpl
    }

    private object PreviewMapSourceImpl : PreviewMapSource {
        override fun load(tile: MapTile): Bitmap? {
            val connection = URL("https://tile.openstreetmap.org/${tile.zoom}/${tile.x}/${tile.y}.png")
                .openConnection() as HttpURLConnection
            return try {
                connection.connectTimeout = 3_000
                connection.readTimeout = 3_000
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("User-Agent", "TripFlow/1.0 (+https://github.com/valente007/TripFlow)")
                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    // Read to EOF so the HTTP cache can retain the complete response.
                    val bytes = connection.inputStream.use { it.readBytes() }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                } else null
            } catch (_: java.io.IOException) {
                null
            } finally {
                connection.disconnect()
            }
        }
    }
}
