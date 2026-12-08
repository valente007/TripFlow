package com.example.tripflow.integration.navigation

import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.NavigationMode
import com.example.tripflow.domain.model.TripAction
import com.example.tripflow.domain.model.TripLocation
import java.io.File
import java.net.URI
import java.net.URLEncoder

internal interface ActionPlatform {
    fun open(uri: String): Boolean
    fun chooseNavigation(destination: String, directions: String): Boolean
    fun dial(number: String): Boolean
    fun message(number: String): Boolean
    fun copy(text: String): Boolean
    fun launchApp(packageName: String): Boolean
    fun openFile(file: File, mime: String, chooseApp: Boolean = false): Boolean
    fun shareFile(file: File, mime: String): Boolean
}

internal sealed interface ActionResult {
    data object Opened : ActionResult
    data object Copied : ActionResult
    data object MissingDetails : ActionResult
    data object MissingFile : ActionResult
    data class Unavailable(val copyText: String? = null, val website: String? = null) : ActionResult
    data class PrepareRide(val destination: String, val packageName: String?, val website: String?) : ActionResult
}

internal class TripActions(
    private val platform: ActionPlatform,
    private val findFile: suspend (tripId: String, path: String) -> File?,
) {
    suspend fun run(tripId: String, action: TripAction, location: TripLocation?): ActionResult {
        val value = action.value?.trim()?.takeIf(String::isNotEmpty)
        val address = location?.let {
            listOfNotNull(it.address, it.localName).distinct().joinToString("\n").ifBlank { it.name }
        }
        val destination = location?.let {
            if (it.latitude != null && it.longitude != null) "${it.latitude},${it.longitude}"
            else it.address ?: it.localName ?: it.name
        } ?: value
        val url = action.url?.takeIf(::isHttps)

        return when (action.type) {
            ActionType.MAP_POINT -> {
                if (destination == null) return ActionResult.MissingDetails
                val query = encode(destination)
                if (platform.open("geo:0,0?q=$query") ||
                    platform.open("https://www.google.com/maps/search/?api=1&query=$query")
                ) ActionResult.Opened else ActionResult.Unavailable(address ?: destination)
            }
            ActionType.NAVIGATION -> {
                if (destination == null) return ActionResult.MissingDetails
                val mode = when (action.mode) {
                    NavigationMode.CYCLING -> "bicycling"
                    else -> action.mode?.wireName
                }
                val modeParam = mode?.let { "&travelmode=$it" }.orEmpty()
                val directions = "https://www.google.com/maps/dir/?api=1&destination=${encode(destination)}$modeParam"
                val genericMap = "geo:0,0?q=${encode(destination)}"
                val opened = platform.chooseNavigation(genericMap, directions)
                if (opened) ActionResult.Opened else ActionResult.Unavailable(address ?: destination)
            }
            ActionType.NEARBY_SEARCH -> {
                val category = action.category ?: value ?: return ActionResult.MissingDetails
                val query = listOfNotNull(category, destination?.takeUnless { it == category }).joinToString(" ")
                val geo = if (location?.latitude != null && location.longitude != null) {
                    "geo:${location.latitude},${location.longitude}?q=${encode(query)}"
                } else "geo:0,0?q=${encode(query)}"
                if (platform.open(geo) ||
                    platform.open("https://www.google.com/maps/search/?api=1&query=${encode(query)}")
                ) ActionResult.Opened else ActionResult.Unavailable(query)
            }
            ActionType.WEBSITE -> openLink(url)
            ActionType.PHONE -> contact(value, platform::dial)
            ActionType.MESSAGE -> when {
                url != null -> openLink(url)
                action.provider.equals("whatsapp", ignoreCase = true) -> contact(value) { number ->
                    val international = number.matches(Regex("\\+[1-9][0-9]{1,14}"))
                    (international && platform.open("https://wa.me/${number.drop(1)}")) || platform.message(number)
                }
                else -> contact(value, platform::message)
            }
            ActionType.COPY_ADDRESS -> copy(value ?: address)
            ActionType.RIDE_HAILING -> {
                val provider = when (action.provider?.lowercase()) {
                    "grab" -> RideProvider("com.grabtaxi.passenger", "https://www.grab.com/")
                    "uber" -> RideProvider("com.ubercab", "https://www.uber.com/")
                    "bolt" -> RideProvider("ee.mtakso.client", "https://bolt.eu/")
                    else -> null
                }
                val copyText = value ?: address ?: destination
                val website = url ?: provider?.website
                if (copyText != null && (provider != null || website != null)) {
                    ActionResult.PrepareRide(copyText, provider?.packageName, website)
                } else openRide(provider?.packageName, website, copyText)
            }
            ActionType.DOCUMENT, ActionType.GPX_NAVIGATION -> {
                val gpx = action.type == ActionType.GPX_NAVIGATION
                val path = action.file
                if (path == null) return if (gpx) ActionResult.MissingDetails else openLink(url)
                val file = findFile(tripId, path)
                val mime = when {
                    gpx && path.startsWith("routes/") && file?.extension.equals("gpx", ignoreCase = true) -> "application/gpx+xml"
                    !gpx && path.startsWith("documents/") && file?.extension.equals("pdf", ignoreCase = true) -> "application/pdf"
                    !gpx && path.startsWith("documents/") && file?.extension.equals("txt", ignoreCase = true) -> "text/plain"
                    else -> null
                }
                when {
                    file == null || mime == null -> if (url == null || gpx) ActionResult.MissingFile else openLink(url)
                    platform.openFile(file, mime, chooseApp = gpx) -> ActionResult.Opened
                    platform.shareFile(file, mime) -> ActionResult.Opened
                    gpx && platform.shareFile(file, "application/octet-stream") -> ActionResult.Opened
                    else -> ActionResult.Unavailable(website = url?.takeUnless { gpx })
                }
            }
        }
    }

    fun openRide(packageName: String?, website: String?, destination: String?): ActionResult = when {
        packageName != null && platform.launchApp(packageName) -> ActionResult.Opened
        website != null && platform.open(website) -> ActionResult.Opened
        packageName != null || website != null || destination != null ->
            ActionResult.Unavailable(destination ?: website)
        else -> ActionResult.MissingDetails
    }

    fun copy(text: String?): ActionResult = when {
        text == null -> ActionResult.MissingDetails
        platform.copy(text) -> ActionResult.Copied
        else -> ActionResult.Unavailable()
    }

    fun openLink(url: String?): ActionResult = when {
        url == null || !isHttps(url) -> ActionResult.MissingDetails
        platform.open(url) -> ActionResult.Opened
        else -> ActionResult.Unavailable(url)
    }

    private fun contact(value: String?, launch: (String) -> Boolean): ActionResult {
        val number = value?.replace(Regex("[().\\-\\s]"), "") ?: return ActionResult.MissingDetails
        if (!number.matches(Regex("\\+?[0-9]+"))) return ActionResult.MissingDetails
        return if (launch(number)) ActionResult.Opened else ActionResult.Unavailable(value)
    }

    private fun isHttps(value: String): Boolean {
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        return uri.scheme == "https" && uri.host != null && uri.userInfo == null
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private data class RideProvider(val packageName: String, val website: String)
}
