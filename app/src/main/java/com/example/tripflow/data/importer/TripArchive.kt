package com.example.tripflow.data.importer

import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.Trip
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

enum class ImportProblem { ARCHIVE, LIMIT, VERSION, CONTENT, REFERENCE, DUPLICATE, READ }

class TripImportException(val problem: ImportProblem) : IOException()

internal data class ValidatedTrip(val trip: Trip, val json: String)

internal class TripArchive(
    private val fileLimit: Long = 20 * MIB,
    private val totalLimit: Long = 100 * MIB,
    private val entryLimit: Int = 1000,
) {
    fun pack(files: File, output: OutputStream, checkCancelled: () -> Unit = {}) {
        ZipOutputStream(output).use { zip ->
            if (!METADATA.all { files.resolve(it).isFile }) fail(ImportProblem.READ)
            files.walkTopDown().filter { it.isFile }.forEach { file ->
                checkCancelled()
                val entry = ZipEntry(file.relativeTo(files).invariantSeparatorsPath)
                validateEntry(entry, 0)
                zip.putNextEntry(entry)
                file.inputStream().use { data ->
                    copyLimited(data, fileLimit, checkCancelled) { bytes, count -> zip.write(bytes, 0, count) }
                }
                zip.closeEntry()
            }
        }
    }

    fun unpack(input: InputStream, archive: File, output: File, checkCancelled: () -> Unit = {}): ValidatedTrip {
        archive.outputStream().use { target ->
            copyLimited(input, totalLimit + 5 * MIB, checkCancelled) { bytes, count -> target.write(bytes, 0, count) }
        }
        val directory = readDirectory(archive)
        val expectedEntries = directory.size
        val files = mutableSetOf<String>()
        val names = mutableSetOf<String>()
        var actualSize = 0L
        try {
            ZipFile(archive).use { zip ->
                if (zip.size() != expectedEntries) fail(ImportProblem.ARCHIVE)
                for (entry in zip.entries()) {
                    checkCancelled()
                    val name = entry.name
                    val unixMode = directory[name] ?: fail(ImportProblem.ARCHIVE)
                    validateEntry(entry, unixMode)
                    if (!names.add(name.trimEnd('/').lowercase(Locale.ROOT))) fail(ImportProblem.ARCHIVE)
                    val destination = File(output, name)
                    if (entry.isDirectory) {
                        if (!destination.mkdirs() && !destination.isDirectory) fail(ImportProblem.ARCHIVE)
                        continue
                    }
                    val limit = if (name in METADATA) minOf(fileLimit, MIB) else fileLimit
                    if (entry.size > limit || entry.size > totalLimit - actualSize) fail(ImportProblem.LIMIT)
                    val parent = destination.parentFile ?: fail(ImportProblem.ARCHIVE)
                    if (!parent.mkdirs() && !parent.isDirectory) fail(ImportProblem.ARCHIVE)
                    val crc = CRC32()
                    val written = zip.getInputStream(entry).use { data ->
                        destination.outputStream().use { target ->
                            copyLimited(data, minOf(limit, totalLimit - actualSize), checkCancelled) { bytes, count ->
                                crc.update(bytes, 0, count)
                                target.write(bytes, 0, count)
                            }
                        }
                    }
                    if (written != entry.size || crc.value != entry.crc) fail(ImportProblem.ARCHIVE)
                    actualSize += written
                    files += name
                }
            }
        } catch (problem: TripImportException) {
            throw problem
        } catch (_: IOException) {
            fail(ImportProblem.ARCHIVE)
        }
        if (names.size != expectedEntries || !files.containsAll(METADATA)) fail(ImportProblem.ARCHIVE)
        val manifest = TripJson.manifest(readUtf8(File(output, "manifest.json")))
        val json = readUtf8(File(output, "trip.json"))
        val trip = TripJson.trip(json, manifest.schemaVersion)
        if (manifest.tripId != trip.id) fail(ImportProblem.CONTENT)
        val activities = trip.days.flatMap { it.activities }
        val images = listOfNotNull(trip.coverImage) + activities.mapNotNull { it.image }
        for (path in images) {
            if (!path.startsWith("images/") || path !in files) fail(ImportProblem.REFERENCE)
        }
        val actions = activities.flatMap { it.actions } +
            trip.information.flatMap { it.actions }
        for (action in actions) {
            val path = action.file
            if (path != null && (path !in files || path in METADATA)) fail(ImportProblem.REFERENCE)
            when (action.type) {
                ActionType.GPX_NAVIGATION -> if (path?.startsWith("routes/") != true) fail(ImportProblem.REFERENCE)
                ActionType.DOCUMENT -> if (path != null && !path.startsWith("documents/")) fail(ImportProblem.REFERENCE)
                else -> Unit
            }
        }
        return ValidatedTrip(trip, json)
    }

    private fun validateEntry(entry: ZipEntry, unixMode: Int) {
        val name = entry.name
        val path = if (entry.isDirectory) name.removeSuffix("/") else name
        val parts = path.split('/')
        if (path.length > 512 || parts.any { it.isBlank() || it == "." || it == ".." } ||
            path.any { it == '\\' || it == ':' || it.isISOControl() }
        ) fail(ImportProblem.ARCHIVE)
        val unixType = unixMode and 0xF000
        if (unixType != 0 && unixType != (if (entry.isDirectory) 0x4000 else 0x8000)) fail(ImportProblem.ARCHIVE)
        if (entry.isDirectory) {
            if (parts.first() !in ASSETS || entry.size != 0L) fail(ImportProblem.ARCHIVE)
        } else if (path !in METADATA) {
            val allowed = ASSETS[parts.first()]
            if (parts.size < 2 || allowed == null || path.substringAfterLast('.', "").lowercase(Locale.ROOT) !in allowed) {
                fail(ImportProblem.ARCHIVE)
            }
        }
    }

    // The platform ZIP reader does not expose Unix modes or encryption flags.
    private fun readDirectory(file: File): Map<String, Int> = RandomAccessFile(file, "r").use { archive ->
        val tailSize = minOf(archive.length(), 65_557).toInt()
        val tail = ByteArray(tailSize)
        archive.seek(archive.length() - tailSize)
        archive.readFully(tail)
        for (offset in tailSize - 22 downTo 0) {
            if (tail.littleEndian(offset, 4) != 0x06054b50L ||
                offset + 22 + tail.littleEndian(offset + 20, 2) != tailSize.toLong()
            ) continue
            val count = tail.littleEndian(offset + 10, 2).toInt()
            val size = tail.littleEndian(offset + 12, 4)
            val start = tail.littleEndian(offset + 16, 4)
            if (count > entryLimit || size > MIB) fail(ImportProblem.LIMIT)
            if (tail.littleEndian(offset + 4, 4) != 0L || tail.littleEndian(offset + 8, 2).toInt() != count ||
                start + size != archive.length() - tailSize + offset
            ) fail(ImportProblem.ARCHIVE)
            return@use readHeaders(archive, start, size.toInt(), count)
        }
        fail(ImportProblem.ARCHIVE)
    }

    private fun readHeaders(archive: RandomAccessFile, start: Long, size: Int, count: Int): Map<String, Int> {
        val headers = ByteArray(size)
        archive.seek(start)
        archive.readFully(headers)
        val modes = mutableMapOf<String, Int>()
        var offset = 0
        repeat(count) {
            if (offset > size - 46 || headers.littleEndian(offset, 4) != 0x02014b50L) fail(ImportProblem.ARCHIVE)
            val nameSize = headers.littleEndian(offset + 28, 2).toInt()
            val next = offset + 46 + nameSize + headers.littleEndian(offset + 30, 2).toInt() +
                headers.littleEndian(offset + 32, 2).toInt()
            val flags = headers.littleEndian(offset + 8, 2).toInt()
            val method = headers.littleEndian(offset + 10, 2).toInt()
            val compressedSize = headers.littleEndian(offset + 20, 4)
            val localOffset = headers.littleEndian(offset + 42, 4)
            if (next > size || nameSize !in 1..2048 || flags and 0x2041 != 0 ||
                (method != ZipEntry.STORED && method != ZipEntry.DEFLATED) || headers.littleEndian(offset + 34, 2) != 0L
            ) fail(ImportProblem.ARCHIVE)
            val nameBytes = headers.copyOfRange(offset + 46, offset + 46 + nameSize)
            val name = try {
                utf8(nameBytes)
            } catch (_: IOException) {
                fail(ImportProblem.ARCHIVE)
            }
            if (modes.put(name, headers.littleEndian(offset + 40, 2).toInt()) != null) fail(ImportProblem.ARCHIVE)
            if (localOffset + 30 + nameSize > start) fail(ImportProblem.ARCHIVE)
            archive.seek(localOffset)
            val local = ByteArray(30).also(archive::readFully)
            val extraSize = local.littleEndian(28, 2)
            if (local.littleEndian(0, 4) != 0x04034b50L || local.littleEndian(6, 2).toInt() != flags ||
                local.littleEndian(8, 2).toInt() != method || local.littleEndian(26, 2).toInt() != nameSize ||
                localOffset + 30 + nameSize + extraSize + compressedSize > start ||
                !ByteArray(nameSize).also(archive::readFully).contentEquals(nameBytes)
            ) fail(ImportProblem.ARCHIVE)
            offset = next
        }
        if (offset != size) fail(ImportProblem.ARCHIVE)
        return modes
    }

    private fun ByteArray.littleEndian(offset: Int, bytes: Int): Long {
        var result = 0L
        repeat(bytes) { index -> result = result or ((this[offset + index].toLong() and 255) shl (8 * index)) }
        return result
    }

    private fun utf8(bytes: ByteArray): String = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(bytes)).toString()

    private fun readUtf8(file: File): String = try {
        utf8(file.readBytes())
    } catch (_: IOException) {
        fail(ImportProblem.CONTENT)
    }

    private fun copyLimited(input: InputStream, limit: Long, checkCancelled: () -> Unit, write: (ByteArray, Int) -> Unit): Long {
        val buffer = ByteArray(8192)
        var copied = 0L
        while (true) {
            checkCancelled()
            val count = input.read(buffer)
            if (count < 0) return copied
            copied += count
            if (copied > limit) fail(ImportProblem.LIMIT)
            write(buffer, count)
        }
    }

    private fun fail(problem: ImportProblem): Nothing = throw TripImportException(problem)

    private companion object {
        const val MIB = 1024L * 1024
        val METADATA = setOf("manifest.json", "trip.json")
        val ASSETS = mapOf(
            "routes" to setOf("gpx"),
            "images" to setOf("jpg", "jpeg", "png", "webp"),
            "documents" to setOf("pdf", "txt"),
        )
    }
}
