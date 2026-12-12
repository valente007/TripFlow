package com.example.tripflow.data.importer

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TripArchiveTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun acceptsTheTwoProjectSamplesAndKeepsTheGpxOffline() {
        val samples = File("../samples")
        for (id in listOf("normandie", "thailande")) {
            val output = temp.newFolder()
            val trip = samples.resolve("$id.trip").inputStream().use {
                TripArchive().unpack(it, temp.newFile(), output).trip
            }
            assertEquals(id, trip.id)
            assertTrue(trip.days.single().activities.isNotEmpty())
            if (id == "normandie") assertTrue(output.resolve("routes/demo.gpx").isFile)
        }
    }

    @Test
    fun acceptsOptionalNearbyPointsAndRejectsAnIncompletePosition() {
        val json = baseTrip.replace(
            "\"nearbyServices\":[]",
            """"nearbyServices":[],"nearbyPoints":[
                {"category":"Cafés","location":{"name":"Café","latitude":49.7,"longitude":0.2}}
            ]""",
        )
        val trip = TripArchive().unpack(pack(tripJson = json).inputStream(), temp.newFile(), temp.newFolder()).trip
        assertEquals("Cafés", trip.nearbyPoints.single().category)
        assertEquals(49.7, trip.nearbyPoints.single().location.latitude!!, 0.0001)
        reject(ImportProblem.CONTENT, pack(tripJson = json.replace(",\"longitude\":0.2", "")))
        reject(ImportProblem.CONTENT, pack(tripJson = json.replace("49.7", "91")))
    }

    @Test
    fun validatesOptionalCoverAndActivityImageReferences() {
        val json = baseTrip.replace(
            "\"nearbyServices\":[]",
            """"nearbyServices":[],"coverImage":"images/cover.jpg"""",
        ).replace(""""id":"visit"""", """"id":"visit","image":"images/visit.png"""")
        val cover = Extra("images/cover.jpg", "cover")
        val thumbnail = Extra("images/visit.png", "thumbnail")
        val output = temp.newFolder()
        val trip = TripArchive().unpack(
            pack(cover, thumbnail, tripJson = json).inputStream(), temp.newFile(), output,
        ).trip
        assertEquals(cover.path, trip.coverImage)
        assertEquals(thumbnail.path, trip.days.single().activities.single().image)
        assertTrue(output.resolve(cover.path).isFile)
        reject(ImportProblem.REFERENCE, pack(cover, tripJson = json))
        reject(ImportProblem.REFERENCE, pack(
            cover, Extra("documents/visit.pdf", "document"),
            tripJson = json.replace(thumbnail.path, "documents/visit.pdf"),
        ))
    }

    @Test
    fun acceptsAllTransferModesAndRequiresBothEndpoints() {
        val v2Manifest = """{"schemaVersion":2,"tripId":"test"}"""
        val planning = baseTrip.replaceFirst("{", """{"type":"planning",""")
        val departure = """"departure":{"name":"Gare de départ"},"""
        val arrival = """"location":{"name":"Gare d'arrivée"},"""
        val transfer = planning.replace(
            """"title":"Visite",""",
            """"title":"Transfert","type":"transfer","transferMode":"train","endTime":"10:00","serviceNumber":"TER 42",$departure$arrival""",
        )
        for (mode in listOf("train", "bus", "boat", "plane", "taxi")) {
            val archive = pack(manifestJson = v2Manifest, tripJson = transfer.replace("train", mode))
            val entry = TripArchive().unpack(archive.inputStream(), temp.newFile(), temp.newFolder())
                .trip.days.single().activities.single()
            assertEquals(mode.uppercase(), entry.transferMode?.name)
            assertEquals("Gare de départ", entry.departure?.name)
            assertEquals("Gare d'arrivée", entry.location?.name)
            assertEquals("TER 42", entry.serviceNumber)
        }
        for (field in listOf(departure, arrival, """"transferMode":"train",""")) {
            reject(ImportProblem.CONTENT, pack(manifestJson = v2Manifest, tripJson = transfer.replace(field, "")))
        }
    }

    @Test
    fun rejectsTraversalAndLinkEntries() {
        val staging = temp.newFolder()
        val output = staging.resolve("files").apply { mkdir() }
        val archive = staging.resolve("trip.zip")
        val problem = assertThrows(TripImportException::class.java) {
            TripArchive().unpack(pack(Extra("../outside.pdf", "forbidden")).inputStream(), archive, output)
        }
        assertEquals(ImportProblem.ARCHIVE, problem.problem)
        assertFalse(staging.resolve("outside.pdf").exists())
        val symlink = pack(Extra("documents/link.pdf", "manifest.json"))
        val central = symlink.indices.last { symlink.hasSignature(it, 1, 2) }
        symlink[central + 40] = 0xff.toByte()
        symlink[central + 41] = 0xa1.toByte()
        reject(ImportProblem.ARCHIVE, symlink)
        reject(ImportProblem.ARCHIVE, pack(Extra("C:/absolute.pdf", "")))
        reject(ImportProblem.ARCHIVE, pack(Extra("documents/run.exe", "")))
    }

    @Test
    fun rejectsDuplicateAndEncryptedEntries() {
        reject(ImportProblem.ARCHIVE, pack(Extra("documents/a.pdf", ""), Extra("documents/A.pdf", "")))
        val encrypted = pack(Extra("documents/demo.pdf", "document"))
        for (index in 0 until encrypted.size - 10) {
            val flag = when {
                encrypted.hasSignature(index, 1, 2) -> index + 8
                encrypted.hasSignature(index, 3, 4) -> index + 6
                else -> continue
            }
            encrypted[flag] = (encrypted[flag].toInt() or 1).toByte()
        }
        reject(ImportProblem.ARCHIVE, encrypted)
    }

    @Test
    fun rejectsUnknownVersionInvalidContentAndMissingAssets() {
        reject(ImportProblem.VERSION, pack(manifestJson = """{"schemaVersion":99,"tripId":"test"}"""))
        reject(ImportProblem.CONTENT, pack(tripJson = baseTrip.replace("Europe/Paris", "Wrong/Zone")))
        reject(ImportProblem.CONTENT, pack(tripJson = baseTrip.replace("2027-06-01", "2027-02-29")))
        reject(ImportProblem.CONTENT, pack(tripJson = baseTrip.replace("08:30", "24:00")))
        reject(ImportProblem.CONTENT, pack(tripJson = baseTrip.replace("https://example.test", "http://example.test")))
        reject(ImportProblem.CONTENT, pack(tripJson = baseTrip.replace("visit", "day")))
        reject(ImportProblem.REFERENCE, pack(tripJson = baseTrip.replace(
            """"type":"website","url":"https://example.test"""",
            """"type":"gpx_navigation","file":"routes/missing.gpx"""",
        )))
    }

    @Test
    fun rejectsSizeAndEntryLimitViolations() {
        reject(ImportProblem.LIMIT, pack(), TripArchive(entryLimit = 1))
        reject(ImportProblem.LIMIT, pack(), TripArchive(fileLimit = 30))
        reject(ImportProblem.LIMIT, pack(), TripArchive(totalLimit = 100))
    }

    private fun reject(expected: ImportProblem, contents: ByteArray, importer: TripArchive = TripArchive()) {
        val error = assertThrows(TripImportException::class.java) {
            importer.unpack(contents.inputStream(), temp.newFile(), temp.newFolder())
        }
        assertEquals(expected, error.problem)
    }

    @Test
    fun acceptsAMultilineWelcomeMessageInVersionTwoAndRejectsOversizeMessages() {
        val v2Manifest = manifest.replace("\"schemaVersion\":1", "\"schemaVersion\":2")
        val prefix = "\"id\":\"test\""
        val json = baseTrip.replace(prefix, "$prefix,\"type\":\"planning\",\"welcomeMessage\":\"Joyeux Noël !\\nDe toute la famille\"")
        val trip = TripArchive().unpack(
            pack(manifestJson = v2Manifest, tripJson = json).inputStream(), temp.newFile(), temp.newFolder(),
        ).trip
        assertEquals("Joyeux Noël !\nDe toute la famille", trip.welcomeMessage)
        reject(ImportProblem.CONTENT, pack(tripJson = json))
        val oversized = json.replace("Joyeux Noël !", "x".repeat(2_001))
        reject(ImportProblem.CONTENT, pack(manifestJson = v2Manifest, tripJson = oversized))
    }

    private fun pack(vararg extras: Extra, manifestJson: String = manifest, tripJson: String = baseTrip): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            (listOf(Extra("manifest.json", manifestJson), Extra("trip.json", tripJson)) + extras).forEach {
                zip.putNextEntry(ZipEntry(it.path))
                zip.write(it.text.toByteArray())
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    private fun ByteArray.hasSignature(offset: Int, first: Int, second: Int) =
        offset + 4 <= size && this[offset] == 0x50.toByte() && this[offset + 1] == 0x4b.toByte() &&
            this[offset + 2] == first.toByte() && this[offset + 3] == second.toByte()

    private data class Extra(val path: String, val text: String)

    private companion object {
        const val manifest = """{"schemaVersion":1,"tripId":"test"}"""
        val baseTrip = """
            {
              "id":"test","name":"Voyage","country":"FR","timezone":"Europe/Paris",
              "nearbyServices":[],"transportModes":["walking"],
              "days":[{"id":"day","date":"2027-06-01","title":"Jour","activities":[
                {"id":"visit","title":"Visite","startTime":"08:30","actions":[
                  {"type":"website","url":"https://example.test","label":"Site"}
                ]}
              ]}]
            }
        """.trimIndent()
    }
}
