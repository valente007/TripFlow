package com.example.tripflow.data.importer

import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.EntryType
import com.example.tripflow.domain.model.RoadMode
import com.example.tripflow.domain.model.TripType
import com.example.tripflow.domain.model.NearbyPoint
import com.example.tripflow.domain.model.NavigationMode
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripAction
import com.example.tripflow.domain.model.TripActivity
import com.example.tripflow.domain.model.TransferMode
import com.example.tripflow.domain.model.TripDay
import com.example.tripflow.domain.model.TripInformation
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.domain.model.TripManifest
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

internal object TripJson {
    private val zones = TimeZone.getAvailableIDs().toSet()
    private val datePattern = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
    private val timePattern = Regex("([01][0-9]|2[0-3]):[0-5][0-9]")

    fun manifest(input: String): TripManifest {
        val fields = parseObject(input)
        val version = fields.primitive("schemaVersion")
        valid(version != null && !version.isString && version.intOrNull != null)
        val number = version?.intOrNull ?: invalid()
        if (number !in 1..2) throw TripImportException(ImportProblem.VERSION)
        fields.only("schemaVersion", "tripId")
        return TripManifest(number, fields.text("tripId"))
    }

    fun coverImage(input: String): String? = parseObject(input).optionalText("coverImage")

    fun trip(input: String, schemaVersion: Int? = null): Trip {
        val fields = parseObject(input)
        fields.only("id", "name", "country", "timezone", "days", "nearbyServices", "transportModes",
            "currency", "language", "demo", "information", "nearbyPoints", "coverImage", "type", "roadMode", "welcomeMessage")
        val zone = fields.text("timezone")
        valid(zone in zones)
        if (schemaVersion == 2) valid("type" in fields)
        if (schemaVersion == 1) valid("type" !in fields && "roadMode" !in fields && "welcomeMessage" !in fields)
        val trip = Trip(
            id = fields.text("id"),
            name = fields.text("name"),
            country = fields.text("country"),
            timezone = zone,
            days = fields.objects("days").map { day(it, schemaVersion) },
            nearbyServices = fields.strings("nearbyServices"),
            transportModes = fields.strings("transportModes"),
            currency = fields.optionalText("currency"),
            language = fields.optionalText("language"),
            demo = fields.flag("demo"),
            information = fields.objects("information", optional = true).map(::information),
            nearbyPoints = fields.objects("nearbyPoints", optional = true).map(::nearbyPoint),
            coverImage = fields.optionalText("coverImage"),
            type = fields.option<TripType>("type") ?: TripType.PLANNING,
            roadMode = fields.option<RoadMode>("roadMode"),
            welcomeMessage = fields.optionalText("welcomeMessage")?.also { valid(it.length <= 2_000) },
        )
        val ids = listOf(trip.id) + trip.days.map { it.id } + trip.days.flatMap { day -> day.activities.map { it.id } }
        valid(ids.size == ids.toSet().size)
        valid((trip.type == TripType.ROADTRIP) == (trip.roadMode != null))
        trip.days.forEach { day ->
            val routes = day.activities.filter { it.type == EntryType.ROUTE }.associateBy { it.id }
            day.activities.forEach { entry ->
                valid(entry.routeId == null || entry.routeId in routes)
                valid(entry.type != EntryType.ROUTE || entry.routeId == null)
                valid(entry.type != EntryType.ROUTE || (entry.departure != null && entry.location != null &&
                    entry.startTime != null && entry.endTime != null && entry.startTime < entry.endTime))
                valid((entry.type == EntryType.TRANSFER) == (entry.transferMode != null))
                valid(entry.serviceNumber == null || entry.type == EntryType.TRANSFER)
                valid(entry.type != EntryType.TRANSFER || (entry.departure != null && entry.location != null &&
                    entry.startTime != null && entry.endTime != null && entry.startTime <= entry.endTime))
                valid(entry.alertMeters == null || entry.type == EntryType.WAYPOINT)
                valid((entry.roadMode == null && entry.distanceMeters == null && entry.gpsTracking == null) ||
                    entry.type == EntryType.ROUTE)
                valid(entry.type != EntryType.WAYPOINT || (
                    trip.type == TripType.ROADTRIP && entry.routeId != null &&
                        entry.location?.latitude != null && entry.location.longitude != null
                ))
            }
        }
        return trip
    }

    private fun day(fields: JsonObject, schemaVersion: Int?): TripDay {
        fields.only("id", "date", "title", "activities")
        val date = fields.text("date")
        valid(datePattern.matches(date) && SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }.run { runCatching { format(parse(date)!!) == date }.getOrDefault(false) })
        return TripDay(fields.text("id"), date, fields.text("title"),
            fields.objects("activities").map { activity(it, schemaVersion) })
    }

    private fun activity(fields: JsonObject, schemaVersion: Int?): TripActivity {
        fields.only("id", "title", "actions", "description", "startTime", "endTime", "fixed", "optional",
            "location", "image", "type", "routeId", "practicalInfo", "departure", "alertMeters", "roadMode", "distanceMeters", "transferMode", "serviceNumber", "gpsTracking")
        if (schemaVersion == 1) valid(fields.keys.none { it in setOf("type", "routeId", "practicalInfo", "departure", "alertMeters", "roadMode", "distanceMeters", "transferMode", "serviceNumber", "gpsTracking") })
        val actions = fields.objects("actions").map(::action)
        valid(actions.count { it.primary } <= 1)
        return TripActivity(
            id = fields.text("id"),
            title = fields.text("title"),
            actions = actions,
            description = fields.optionalText("description"),
            image = fields.optionalText("image"),
            startTime = fields.optionalTime("startTime"),
            endTime = fields.optionalTime("endTime"),
            fixed = fields.flag("fixed"),
            optional = fields.flag("optional"),
            location = fields["location"]?.let { location(it as? JsonObject ?: invalid()) },
            type = fields.option<EntryType>("type") ?: EntryType.ACTIVITY,
            routeId = fields.optionalText("routeId"),
            practicalInfo = fields.optionalText("practicalInfo"),
            departure = fields["departure"]?.let { location(it as? JsonObject ?: invalid()) },
            roadMode = fields.option<RoadMode>("roadMode"),
            transferMode = fields.option<TransferMode>("transferMode"),
            serviceNumber = fields.optionalText("serviceNumber"),
            gpsTracking = fields.primitive("gpsTracking")?.let { fields.flag("gpsTracking") },
            distanceMeters = fields.primitive("distanceMeters")?.let {
                valid(!it.isString)
                it.intOrNull?.takeIf { meters -> meters > 0 } ?: invalid()
            },
            alertMeters = fields.primitive("alertMeters")?.let {
                valid(!it.isString)
                it.intOrNull?.takeIf { meters -> meters in 1..5000 } ?: invalid()
            },
        )
    }

    private inline fun <reified T : Enum<T>> JsonObject.option(key: String): T? =
        optionalText(key)?.let { value -> enumValues<T>().firstOrNull { it.name.lowercase() == value } ?: invalid() }

    private fun location(fields: JsonObject): TripLocation {
        fields.only("name", "localName", "address", "latitude", "longitude")
        return TripLocation(
            fields.text("name"), fields.optionalText("localName"), fields.optionalText("address"),
            fields.number("latitude", -90.0..90.0), fields.number("longitude", -180.0..180.0),
        )
    }

    private fun nearbyPoint(fields: JsonObject): NearbyPoint {
        fields.only("category", "location")
        val point = location(fields["location"] as? JsonObject ?: invalid())
        valid(point.latitude != null && point.longitude != null)
        return NearbyPoint(fields.text("category"), point)
    }

    private fun information(fields: JsonObject): TripInformation {
        fields.only("title", "text", "actions")
        return TripInformation(fields.text("title"), fields.text("text"), fields.objects("actions").map(::action))
    }

    private fun action(fields: JsonObject): TripAction {
        fields.only("type", "label", "provider", "primary", "file", "url", "category", "mode", "value")
        val type = fields.text("type")
        val url = fields.optionalText("url")
        if (url != null) {
            val parsed = runCatching { URI(url) }.getOrNull()
            valid(url.startsWith("https://") && parsed?.host != null && parsed.userInfo == null)
        }
        val mode = fields.optionalText("mode")
        return TripAction(
            type = ActionType.entries.firstOrNull { it.wireName == type } ?: invalid(),
            label = fields.text("label"),
            provider = fields.optionalText("provider"),
            primary = fields.flag("primary"),
            file = fields.optionalText("file"),
            url = url,
            category = fields.optionalText("category"),
            mode = mode?.let { value -> NavigationMode.entries.firstOrNull { it.wireName == value } ?: invalid() },
            value = fields.optionalText("value"),
        )
    }

    private fun parseObject(input: String): JsonObject {
        // Bound nesting before parsing arbitrary input.
        var depth = 0
        var quoted = false
        var escaped = false
        for (char in input) {
            if (quoted) {
                if (escaped) escaped = false
                else if (char == '\\') escaped = true
                else if (char == '"') quoted = false
            } else {
                when (char) {
                    '"' -> quoted = true
                    '{', '[' -> valid(++depth <= 16)
                    '}', ']' -> depth--
                }
            }
        }
        return try {
            Json.parseToJsonElement(input) as? JsonObject ?: invalid()
        } catch (_: IllegalArgumentException) {
            invalid()
        }
    }

    private fun JsonObject.only(vararg names: String) = valid(keys.all { it in names })
    private fun JsonObject.primitive(key: String) = this[key]?.let { it as? JsonPrimitive ?: invalid() }
    private fun JsonObject.optionalText(key: String) = primitive(key)?.let {
        valid(it.isString && it.content.isNotBlank())
        it.content
    }
    private fun JsonObject.text(key: String) = optionalText(key) ?: invalid()
    private fun JsonObject.optionalTime(key: String) = optionalText(key)?.also { valid(timePattern.matches(it)) }
    private fun JsonObject.flag(key: String) = primitive(key)?.let {
        valid(!it.isString)
        it.booleanOrNull ?: invalid()
    } ?: false
    private fun JsonObject.number(key: String, range: ClosedFloatingPointRange<Double>) = primitive(key)?.let {
        val value = it.doubleOrNull
        valid(!it.isString && value != null && value in range)
        value
    }
    private fun JsonObject.array(key: String) = this[key] as? JsonArray ?: invalid()
    private fun JsonObject.objects(key: String, optional: Boolean = false): List<JsonObject> =
        if (optional && key !in this) emptyList() else array(key).map { it as? JsonObject ?: invalid() }
    private fun JsonObject.strings(key: String) = array(key).map {
        val value = it as? JsonPrimitive ?: invalid()
        valid(value.isString && value.content.isNotBlank())
        value.content
    }
    private fun valid(condition: Boolean) { if (!condition) invalid() }
    private fun invalid(): Nothing = throw TripImportException(ImportProblem.CONTENT)
}
