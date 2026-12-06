package com.example.tripflow.data.importer

import com.example.tripflow.domain.model.ActionType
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
    fun importsNormandyWithThreeUsableGpxFiles() {
        validatePack("normandie_velo", days = 4, photos = 6, routes = 3)
    }

    @Test
    fun importsThailandWithOfflinePhotosAndGrabActions() {
        validatePack("thailande_famille", days = 15, photos = 8, routes = 0)
    }

    private fun validatePack(name: String, days: Int, photos: Int, routes: Int) {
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
    }
}
