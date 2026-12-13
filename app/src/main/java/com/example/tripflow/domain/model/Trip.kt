package com.example.tripflow.domain.model

import kotlinx.serialization.Serializable

data class Trip(
    val id: String,
    val name: String,
    val country: String,
    val timezone: String,
    val days: List<TripDay>,
    val nearbyServices: List<String>,
    val transportModes: List<String>,
    val currency: String? = null,
    val language: String? = null,
    val demo: Boolean = false,
    val information: List<TripInformation> = emptyList(),
    val nearbyPoints: List<NearbyPoint> = emptyList(),
    val coverImage: String? = null,
    val type: TripType = TripType.PLANNING,
    val roadMode: RoadMode? = null,
    val welcomeMessage: String? = null,
)

enum class TripType { PLANNING, ROADTRIP }

enum class RoadMode(val navigation: NavigationMode, val defaultWaypointAlertMeters: Int) {
    CYCLING(NavigationMode.CYCLING, 200),
    MOTORCYCLE(NavigationMode.MOTORCYCLE, 1_500),
    DRIVING(NavigationMode.DRIVING, 2_000),
    WALKING(NavigationMode.WALKING, 100),
}

enum class EntryType { ACTIVITY, ROUTE, WAYPOINT, PAUSE, LODGING, TRANSFER }

enum class TransferMode { TRAIN, BUS, BOAT, PLANE, TAXI }

data class NearbyPoint(val category: String, val location: TripLocation)

data class TripManifest(val schemaVersion: Int, val tripId: String)

data class TripDay(
    val id: String,
    val date: String,
    val title: String,
    val activities: List<TripActivity>,
)

@Serializable
data class TripActivity(
    val id: String,
    val title: String,
    val actions: List<TripAction>,
    val description: String? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val fixed: Boolean = false,
    val optional: Boolean = false,
    val location: TripLocation? = null,
    val image: String? = null,
    val type: EntryType = EntryType.ACTIVITY,
    val routeId: String? = null,
    val practicalInfo: String? = null,
    val departure: TripLocation? = null,
    val alertMeters: Int? = null,
    val roadMode: RoadMode? = null,
    val distanceMeters: Int? = null,
    val transferMode: TransferMode? = null,
    val serviceNumber: String? = null,
    val gpsTracking: Boolean? = null,
)

internal fun TripActivity.usesGpsTracking(tripType: TripType): Boolean =
    type == EntryType.ROUTE && (gpsTracking ?: (tripType == TripType.ROADTRIP))

internal fun TripActivity.waypointAlertMeters(roadMode: RoadMode?): Int? =
    if (type == EntryType.WAYPOINT) alertMeters ?: roadMode?.defaultWaypointAlertMeters else null

internal fun TripActivity.routeRoadMode(default: RoadMode?): RoadMode? =
    roadMode ?: RoadMode.entries.firstOrNull {
        it.navigation == actions.firstOrNull { action -> action.type == ActionType.NAVIGATION }?.mode
    } ?: default

@Serializable
data class TripLocation(
    val name: String,
    val localName: String? = null,
    val address: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

data class TripInformation(
    val title: String,
    val text: String,
    val actions: List<TripAction>,
)

@Serializable
data class TripAction(
    val type: ActionType,
    val label: String,
    val provider: String? = null,
    val primary: Boolean = false,
    val file: String? = null,
    val url: String? = null,
    val category: String? = null,
    val mode: NavigationMode? = null,
    val value: String? = null,
)

enum class ActionType(val wireName: String) {
    NAVIGATION("navigation"),
    MAP_POINT("map_point"),
    GPX_NAVIGATION("gpx_navigation"),
    RIDE_HAILING("ride_hailing"),
    WEBSITE("website"),
    NEARBY_SEARCH("nearby_search"),
    DOCUMENT("document"),
    PHONE("phone"),
    MESSAGE("message"),
    COPY_ADDRESS("copy_address"),
}

enum class NavigationMode(val wireName: String) {
    WALKING("walking"),
    CYCLING("cycling"),
    DRIVING("driving"),
    TRANSIT("transit"),
    MOTORCYCLE("two-wheeler"),
}
