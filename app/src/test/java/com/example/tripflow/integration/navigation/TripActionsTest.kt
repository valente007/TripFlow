package com.example.tripflow.integration.navigation

import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.NavigationMode
import com.example.tripflow.domain.model.TripAction
import com.example.tripflow.domain.model.TripLocation
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TripActionsTest {
    private val platform = FakePlatform()
    private val actions = TripActions(platform) { tripId, path ->
        if (tripId == "trip") File(path) else null
    }

    @Test
    fun cyclingDirectionsEncodeDestinationWithoutSendingOrigin() = runBlocking {
        platform.accept = { true }
        val action = TripAction(ActionType.NAVIGATION, "Itinéraire", mode = NavigationMode.CYCLING)
        val location = TripLocation("Départ", address = "Étretat & plage")
        assertEquals(ActionResult.Opened, actions.run("trip", action, location))
        assertEquals(
            listOf("choose:geo:0,0?q=%C3%89tretat%20%26%20plage",
                "https://www.google.com/maps/dir/?api=1&destination=%C3%89tretat%20%26%20plage&travelmode=bicycling"),
            platform.calls,
        )
    }

    @Test
    fun navigationOffersBothTargetsAndFallsBackToCopy() = runBlocking {
        val action = TripAction(ActionType.NAVIGATION, "Plan")
        val location = TripLocation("Temple", localName = "วัด", latitude = 13.75, longitude = 100.5)
        assertEquals(ActionResult.Unavailable("วัด"), actions.run("trip", action, location))
        assertEquals("choose:geo:0,0?q=13.75%2C100.5", platform.calls.first())
        assertEquals("https://www.google.com/maps/dir/?api=1&destination=13.75%2C100.5", platform.calls.last())
        platform.accept = { it.startsWith("copy:") }
        assertEquals(ActionResult.Copied, actions.copy("วัด"))
        assertEquals("copy:วัด", platform.calls.last())
    }

    @Test
    fun nearbySearchUsesTheChosenCoordinatesAndFallsBackToAWebSearch() = runBlocking {
        platform.accept = { it.startsWith("https:") }
        val action = TripAction(ActionType.NEARBY_SEARCH, "Café", category = "Café")
        val location = TripLocation("Lieu", latitude = 49.7, longitude = 0.2)
        assertEquals(ActionResult.Opened, actions.run("trip", action, location))
        assertEquals(
            listOf(
                "geo:49.7,0.2?q=Caf%C3%A9%2049.7%2C0.2",
                "https://www.google.com/maps/search/?api=1&query=Caf%C3%A9%2049.7%2C0.2",
            ),
            platform.calls,
        )
    }

    @Test
    fun rideOffersCopyBeforeOpeningAppOrWebsite() = runBlocking {
        val action = TripAction(ActionType.RIDE_HAILING, "Grab", provider = "grab")
        val ride = actions.run("trip", action, TripLocation("Temple")) as ActionResult.PrepareRide
        assertEquals(emptyList<String>(), platform.calls)
        platform.accept = { it.startsWith("https:") }
        assertEquals(ActionResult.Opened, actions.openRide(ride.packageName, ride.website, ride.destination))
        assertEquals(listOf("app:com.grabtaxi.passenger", "https://www.grab.com/"), platform.calls)
        platform.accept = { false }
        assertEquals(ActionResult.Unavailable("Temple"), actions.openRide(ride.packageName, ride.website, ride.destination))
    }

    @Test
    fun gpxOpensWithAChooserBeforeTryingToShare() = runBlocking {
        platform.accept = { it == "choose:application/gpx+xml:route.gpx" }
        val action = TripAction(ActionType.GPX_NAVIGATION, "Ouvrir le GPX", file = "routes/route.gpx")
        assertEquals(ActionResult.Opened, actions.run("trip", action, null))
        assertEquals(listOf("choose:application/gpx+xml:route.gpx"), platform.calls)
    }

    @Test
    fun gpxFallsBackToGenericSharingIfNoAppOpensOrSharesItAsGpx() = runBlocking {
        platform.accept = { it == "share:application/octet-stream:route.gpx" }
        val action = TripAction(ActionType.GPX_NAVIGATION, "Partager", provider = "geovelo", file = "routes/route.gpx")
        assertEquals(ActionResult.Opened, actions.run("trip", action, null))
        assertEquals(
            listOf(
                "choose:application/gpx+xml:route.gpx",
                "share:application/gpx+xml:route.gpx",
                "share:application/octet-stream:route.gpx",
            ),
            platform.calls,
        )
        platform.calls.clear()
        assertEquals(ActionResult.MissingFile, actions.run("another-trip", action, null))
        assertEquals(emptyList<String>(), platform.calls)
    }

    @Test
    fun documentFallsBackToSharingThenOffersWebVersion() = runBlocking {
        val action = TripAction(ActionType.DOCUMENT, "Billet", file = "documents/billet.pdf", url = "https://example.org/billet")
        assertEquals(ActionResult.Unavailable(website = action.url), actions.run("trip", action, null))
        assertEquals(listOf("file:application/pdf:billet.pdf", "share:application/pdf:billet.pdf"), platform.calls)
    }

    @Test
    fun phoneFailureOffersCopyAndRejectsDialCodes() = runBlocking {
        val action = TripAction(ActionType.PHONE, "Appeler", value = "+33 123-456-789")
        assertEquals(ActionResult.Unavailable(action.value), actions.run("trip", action, null))
        assertEquals(listOf("dial:+33123456789"), platform.calls)
        assertEquals(ActionResult.MissingDetails, actions.run("trip", action.copy(value = "*123#"), null))
        assertEquals(1, platform.calls.size)
    }

    @Test
    fun messagingFallsBackToSmsAndUnsafeWebLinksAreRejected() = runBlocking {
        val action = TripAction(ActionType.MESSAGE, "Écrire", provider = "whatsapp", value = "+33 123456789")
        platform.accept = { it.startsWith("sms:") }
        assertEquals(ActionResult.Opened, actions.run("trip", action, null))
        assertEquals(listOf("https://wa.me/33123456789", "sms:+33123456789"), platform.calls)
        val site = TripAction(ActionType.WEBSITE, "Site", url = "http://example.org")
        assertEquals(ActionResult.MissingDetails, actions.run("trip", site, null))
        assertFalse(platform.calls.any { it.startsWith("http:") })
    }

    private class FakePlatform : ActionPlatform {
        val calls = mutableListOf<String>()
        var accept: (String) -> Boolean = { false }

        private fun attempt(call: String): Boolean {
            calls.add(call)
            return accept(call)
        }

        override fun open(uri: String) = attempt(uri)
        override fun chooseNavigation(destination: String, directions: String): Boolean {
            val opened = attempt("choose:$destination")
            calls.add(directions)
            return opened
        }
        override fun dial(number: String) = attempt("dial:$number")
        override fun message(number: String) = attempt("sms:$number")
        override fun copy(text: String) = attempt("copy:$text")
        override fun launchApp(packageName: String) = attempt("app:$packageName")
        override fun openFile(file: File, mime: String, chooseApp: Boolean): Boolean {
            val operation = if (chooseApp) "choose" else "file"
            return attempt("$operation:$mime:${file.name}")
        }
        override fun shareFile(file: File, mime: String) = attempt("share:$mime:${file.name}")
    }
}
