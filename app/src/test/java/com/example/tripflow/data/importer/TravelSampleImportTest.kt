package com.example.tripflow.data.importer

import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.EntryType
import com.example.tripflow.domain.model.RoadMode
import com.example.tripflow.domain.model.Trip
import java.io.File
import javax.imageio.ImageIO
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TravelSampleImportTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun importsNormandyWithTwoRoutesPerDay() {
        val trip = validatePack("normandie_velo", days = 4, photos = 7, routes = 5)
        assertEquals(RoadMode.CYCLING, trip.roadMode)
        assertTrue(trip.days.flatMap { it.activities }.any { it.type == EntryType.PAUSE })
        assertTrue(trip.days.flatMap { it.activities }.any { it.type == EntryType.LODGING })
        trip.days.forEach { day ->
            val routes = day.activities.filter { it.type == EntryType.ROUTE }
            assertEquals(2, routes.size)
            assertTrue(day.activities.any { it.type == EntryType.ACTIVITY && it.routeId != null })
            assertTrue(routes.all { route ->
                day.activities.any { it.type == EntryType.WAYPOINT && it.routeId == route.id }
            })
        }
    }

    @Test
    fun importsThailandWithOfflinePhotosAndGrabActions() {
        validatePack("thailande_famille", days = 15, photos = 8, routes = 0)
    }

    @Test
    fun exportsAnImportablePackWithItsOriginalMetadataAndAssets() {
        val archive = TripArchive()
        val imported = temp.newFolder()
        val original = File("../samples/normandie_velo.trip").inputStream().use {
            archive.unpack(it, temp.newFile(), imported)
        }
        val exported = temp.newFile()
        archive.pack(imported, exported.outputStream())

        val restored = temp.newFolder()
        val roundTrip = exported.inputStream().use { archive.unpack(it, temp.newFile(), restored) }
        assertEquals(original, roundTrip)
        val assets = imported.walkTopDown().filter(File::isFile).map { it.relativeTo(imported).path }.toSet()
        assertEquals(assets, restored.walkTopDown().filter(File::isFile).map { it.relativeTo(restored).path }.toSet())
        assets.forEach { path ->
            assertArrayEquals(path, imported.resolve(path).readBytes(), restored.resolve(path).readBytes())
        }
    }

    private fun validatePack(name: String, days: Int, photos: Int, routes: Int): Trip {
        val samples = File("../samples")
        val source = samples.resolve("sources/$name")
        val extracted = temp.newFolder()
        val trip = samples.resolve("$name.trip").inputStream().use {
            TripArchive().unpack(it, temp.newFile(), extracted).trip
        }
        assertEquals(days, trip.days.size)
        assertTrue(trip.days.all { day -> day.activities.any { it.image != null } })
        assertNotNull(trip.coverImage)
        assertTrue(trip.nearbyPoints.isNotEmpty())

        val activities = trip.days.flatMap { it.activities }
        val actions = activities.flatMap { it.actions } + trip.information.flatMap { it.actions }
        val images = (listOfNotNull(trip.coverImage) + activities.mapNotNull { it.image }).toSet()
        assertEquals(photos, images.size)
        images.forEach { path ->
            val bitmap = ImageIO.read(extracted.resolve(path))
            assertNotNull(path, bitmap)
            assertTrue(path, bitmap.width >= 300 && bitmap.height >= 300)
        }

        val routeFiles = actions.filter { it.type == ActionType.GPX_NAVIGATION }.map { it.file }.toSet()
        assertEquals(routes, routeFiles.size)
        val xml = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }.newDocumentBuilder()
        routeFiles.forEach { path ->
            val root = xml.parse(extracted.resolve(checkNotNull(path))).documentElement
            assertEquals("gpx", root.localName)
            assertTrue(root.getElementsByTagNameNS(root.namespaceURI, "trkpt").length > 100)
        }

        assertTrue(actions.any { it.type == ActionType.NAVIGATION })
        assertEquals(routes == 0, actions.any { it.type == ActionType.RIDE_HAILING && it.provider == "grab" })
        assertTrue(extracted.resolve("documents/preparer-le-voyage.txt").isFile)
        assertTrue(extracted.resolve("documents/credits-photos.txt").isFile)
        extracted.walkTopDown().filter(File::isFile).forEach { file ->
            val path = file.relativeTo(extracted).path
            assertArrayEquals(path, source.resolve(path).readBytes(), file.readBytes())
        }
        return trip
    }
}
