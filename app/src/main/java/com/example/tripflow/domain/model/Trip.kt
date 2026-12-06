package com.example.tripflow.domain.model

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
)

data class NearbyPoint(val category: String, val location: TripLocation)

data class TripManifest(val schemaVersion: Int, val tripId: String)

data class TripDay(
    val id: String,
    val date: String,
    val title: String,
    val activities: List<TripActivity>,
)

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
)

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
}
