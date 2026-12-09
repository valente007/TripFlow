package com.example.tripflow.data.repository

import com.example.tripflow.domain.model.Trip
import java.io.File
import java.io.InputStream
import java.io.OutputStream

data class ImportedTripSummary(val id: String, val name: String, val coverImage: String? = null)
data class TripLibrarySnapshot(val imported: List<ImportedTripSummary>, val active: Trip?)

interface TripLibrary {
    suspend fun load(): TripLibrarySnapshot
    suspend fun importTrip(open: () -> InputStream?): TripLibrarySnapshot
    suspend fun exportTrip(tripId: String, open: () -> OutputStream?)
    suspend fun select(tripId: String?): TripLibrarySnapshot
    suspend fun delete(tripId: String): TripLibrarySnapshot
    suspend fun findFile(tripId: String, path: String): File?
}
