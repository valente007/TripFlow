package com.example.tripflow.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tripflow.data.importer.ImportProblem
import com.example.tripflow.data.importer.TripImportException
import com.example.tripflow.data.repository.ImportedTripSummary
import com.example.tripflow.data.repository.ProgressRepository
import com.example.tripflow.data.repository.TripLibrary
import com.example.tripflow.data.repository.TripLibrarySnapshot
import com.example.tripflow.data.repository.TripRepository
import com.example.tripflow.domain.model.ActivityProgress
import com.example.tripflow.domain.model.ActivityStatus
import com.example.tripflow.domain.model.canRecordVisit
import com.example.tripflow.domain.model.ActivityEdit
import com.example.tripflow.domain.model.TripActivity
import com.example.tripflow.domain.model.TileDirection
import com.example.tripflow.domain.model.moveTile
import com.example.tripflow.domain.model.TripType
import com.example.tripflow.domain.model.ProgramAction
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripDay
import com.example.tripflow.domain.model.applyAction
import com.example.tripflow.domain.model.initialDay
import com.example.tripflow.domain.model.localDate
import com.example.tripflow.domain.model.EntryType
import com.example.tripflow.domain.model.routeParents
import com.example.tripflow.domain.model.program
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TripTab { PROGRAM, NEARBY, INFORMATION, SETTINGS }
enum class ProgressError { LOAD, SAVE }
enum class LibraryNotice { IMPORTED, DELETED, EXPORTED, EXPORT_FAILED }

data class LibraryState(
    val imported: List<ImportedTripSummary> = emptyList(),
    val activeId: String? = null,
    val busy: Boolean = true,
    val problem: ImportProblem? = null,
    val notice: LibraryNotice? = null,
)

data class ProgramState(
    val trip: Trip,
    val day: TripDay?,
    val progress: Map<String, List<ActivityProgress>> = emptyMap(),
    val loading: Boolean = true,
    val saving: Boolean = false,
    val error: ProgressError? = null,
) {
    val entries get() = day?.program(progress[day.id].orEmpty()).orEmpty()
    val roadTrip get() = trip.type == TripType.ROADTRIP
    val activeDay get() = trip.days.firstOrNull { candidate ->
        candidate.program(progress[candidate.id].orEmpty()).any {
            it.type == EntryType.ROUTE && it.progress.status == ActivityStatus.IN_PROGRESS
        }
    }
}

class TripFlowViewModel(
    repository: TripRepository,
    private val savedStateHandle: SavedStateHandle,
    private val progressRepository: ProgressRepository,
    private val tripLibrary: TripLibrary,
    private val onScheduleChanged: suspend () -> Unit = {},
) : ViewModel() {
    private val demoTrip = repository.getActiveTrip()
    private val mutableLibrary = MutableStateFlow(LibraryState())
    val library = mutableLibrary.asStateFlow()
    val selectedTab = savedStateHandle.getStateFlow("selected_tab", TripTab.PROGRAM.name)
    private val mutableProgram = MutableStateFlow(
        ProgramState(demoTrip, demoTrip.initialDay()),
    )
    val program = mutableProgram.asStateFlow()
    private var lastLocalDate = demoTrip.localDate()

    init {
        viewModelScope.launch {
            try {
                applyLibrary(tripLibrary.load())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableLibrary.update { it.copy(problem = ImportProblem.READ) }
                loadProgress(demoTrip)
            } finally {
                mutableLibrary.update { it.copy(busy = false) }
            }
        }
    }

    fun importTrip(open: () -> InputStream?) = changeLibrary(LibraryNotice.IMPORTED) {
        tripLibrary.importTrip(open)
    }

    fun exportTrip(tripId: String, open: () -> OutputStream?) {
        if (library.value.busy || program.value.saving || program.value.loading) return
        mutableLibrary.update { it.copy(busy = true, problem = null, notice = null) }
        viewModelScope.launch {
            try {
                tripLibrary.exportTrip(tripId, open)
                mutableLibrary.update { it.copy(notice = LibraryNotice.EXPORTED) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableLibrary.update { it.copy(notice = LibraryNotice.EXPORT_FAILED) }
            } finally {
                mutableLibrary.update { it.copy(busy = false) }
            }
        }
    }

    fun selectTrip(id: String?) = changeLibrary { tripLibrary.select(id) }

    fun deleteTrip(id: String) = changeLibrary(LibraryNotice.DELETED) { tripLibrary.delete(id) }

    internal suspend fun findTripFile(tripId: String, path: String) = tripLibrary.findFile(tripId, path)

    private fun changeLibrary(notice: LibraryNotice? = null, operation: suspend () -> TripLibrarySnapshot) {
        if (library.value.busy || program.value.saving || program.value.loading) return
        mutableLibrary.update { it.copy(busy = true, problem = null, notice = null) }
        viewModelScope.launch {
            try {
                applyLibrary(operation())
                mutableLibrary.update { it.copy(notice = notice) }
                onScheduleChanged()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (problem: TripImportException) {
                mutableLibrary.update { it.copy(problem = problem.problem) }
            } catch (_: Exception) {
                mutableLibrary.update { it.copy(problem = ImportProblem.READ) }
            } finally {
                mutableLibrary.update { it.copy(busy = false) }
            }
        }
    }

    private suspend fun applyLibrary(snapshot: TripLibrarySnapshot) {
        val trip = snapshot.active ?: demoTrip
        val current = program.value
        if (current.trip.id != trip.id || current.loading) {
            val rememberedDay = savedStateHandle.get<String>("selected_day")
                ?.takeIf { savedStateHandle.get<String>("selected_trip") == trip.id }
            lastLocalDate = trip.localDate()
            val day = trip.days.firstOrNull { it.date == lastLocalDate }
                ?: trip.days.firstOrNull { it.id == rememberedDay } ?: trip.initialDay()
            mutableProgram.value = ProgramState(trip, day)
            loadProgress(trip)
        }
        mutableLibrary.update { it.copy(imported = snapshot.imported, activeId = snapshot.active?.id) }
    }


    fun selectTab(tab: TripTab) {
        savedStateHandle["selected_tab"] = tab.name
    }

    fun selectDay(day: TripDay) {
        savedStateHandle["selected_trip"] = program.value.trip.id
        savedStateHandle["selected_day"] = day.id
        mutableProgram.update { it.copy(day = day) }
    }

    fun openTodayAfterDateChange() {
        val trip = program.value.trip
        val today = trip.localDate()
        if (today == lastLocalDate) return
        lastLocalDate = today
        trip.days.firstOrNull { it.date == today }?.let(::selectDay)
    }

    fun reloadProgress() {
        val state = program.value
        if (state.loading || state.saving || library.value.busy) return
        mutableProgram.update { it.copy(loading = true, error = null) }
        viewModelScope.launch { loadProgress(state.trip) }
    }

    private suspend fun loadProgress(trip: Trip) {
        try {
            var saved = progressRepository.load(trip.id)
            val running = trip.days.flatMap { day ->
                day.program(saved[day.id].orEmpty()).filter {
                    it.type == EntryType.ROUTE && it.progress.status == ActivityStatus.IN_PROGRESS
                }.map { day.id to it.activity.id }
            }
            if (running.isNotEmpty()) {
                val (dayId, routeId) = running.firstOrNull { it.first == program.value.day?.id } ?: running.first()
                val otherRoutes = running.filter { it.first == dayId && it.second != routeId }.map { it.second }.toSet()
                val rows = saved[dayId].orEmpty().map {
                    if (it.activityId in otherRoutes) it.copy(status = ActivityStatus.COMPLETED)
                    else it
                }
                saved = progressRepository.startRoute(trip.id, dayId, rows)
            }
            mutableProgram.update { it.copy(progress = saved, loading = false) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            mutableProgram.update { it.copy(loading = false, error = ProgressError.LOAD) }
        }
    }

    fun act(activityId: String, action: ProgramAction) {
        val state = program.value
        val day = state.day ?: return
        val updated = state.entries.applyAction(activityId, action) ?: return
        val startsRoute = action == ProgramAction.START && state.entries.any {
            it.activity.id == activityId && it.type == EntryType.ROUTE
        }
        save(day, updated, startsRoute)
    }

    fun resetTrip(tripId: String, onSaved: () -> Unit) {
        if (program.value.trip.id != tripId) return
        persist {
            val progress = progressRepository.resetTrip(tripId)
            mutableProgram.update { it.copy(progress = progress) }
            onSaved()
        }
    }

    fun resetDay() {
        val state = program.value
        val day = state.day ?: return
        save(day, state.entries.map { it.progress.copy(status = ActivityStatus.UPCOMING) })
    }

    internal fun recordVisits(tripId: String, dayId: String, ids: Set<String>) {
        val state = program.value
        if (state.trip.id != tripId) return
        val day = state.activeDay?.takeIf { it.id == dayId } ?: return
        val entries = day.program(state.progress[dayId].orEmpty())
        val visits = entries.filter { it.activity.id in ids && it.canRecordVisit }.mapTo(hashSetOf()) { it.activity.id }
        if (visits.isEmpty()) return
        save(day, entries.map { entry ->
            if (entry.activity.id in visits) entry.progress.copy(status = ActivityStatus.COMPLETED)
            else entry.progress
        })
    }

    internal fun moveTile(id: String, direction: TileDirection) {
        val state = program.value
        val day = state.day ?: return
        val reordered = state.entries.moveTile(id, direction) ?: return
        save(day, reordered)
    }

    internal fun addTile(type: EntryType, title: String, onSaved: (String) -> Unit) {
        val name = title.trim().takeIf(String::isNotEmpty) ?: return
        val state = program.value
        val day = state.day ?: return
        if (type == EntryType.WAYPOINT && !state.roadTrip) return
        val id = "tile-${UUID.randomUUID()}"
        val details = TripActivity(id, name, emptyList(), type = type)
        val edit = ActivityEdit(name, "", null, null, "", details, addedTile = true)
        val entries = state.entries.map { it.progress }.mapIndexed { index, progress -> progress.copy(position = index) }
        save(day, entries + ActivityProgress(id, entries.size, edit = edit), onSaved = { onSaved(id) })
    }


    fun editActivity(id: String, edit: ActivityEdit, onSaved: () -> Unit) {
        if (!edit.isValid()) return
        val state = program.value
        val day = state.day ?: return
        val entries = state.entries
        val target = entries.firstOrNull { it.activity.id == id } ?: return
        val details = edit.details
        if (details != null) {
            if (details.routeId != null && details.routeId != target.activity.routeId && entries.none {
                    it.type == EntryType.ROUTE && it.activity.id == details.routeId && it.activity.id != id
                }
            ) return
            if (details.type == EntryType.WAYPOINT && !state.roadTrip) return
            if (details.type != target.type && (
                    target.progress.status == ActivityStatus.IN_PROGRESS || id in entries.routeParents().values
                )
            ) return
        }
        val persistedEdit = edit.copy(
            addedTile = target.progress.edit?.addedTile == true,
            standalone = target.progress.edit?.standalone == true && details?.routeId == null,
        )
        val assets = if (details == null) emptyList() else listOfNotNull(details.image) + details.actions.mapNotNull { it.file }
        save(day, entries.map {
            if (it.activity.id == id) it.progress.copy(edit = persistedEdit, shiftMinutes = 0) else it.progress
        }, assets = assets, onSaved = onSaved)
    }

    fun deleteActivity(id: String) {
        val state = program.value
        val day = state.day ?: return
        if (state.entries.none { it.activity.id == id }) return
        save(day, state.entries.map {
            if (it.activity.id == id) it.progress.copy(deleted = true) else it.progress
        })
    }

    private fun save(
        day: TripDay,
        updated: List<ActivityProgress>,
        startsRoute: Boolean = false,
        assets: List<String> = emptyList(),
        onSaved: () -> Unit = {},
    ) {
        val state = program.value
        val saved = updated + state.progress[day.id].orEmpty().filter { it.deleted }
        persist {
            check(assets.all { findTripFile(state.trip.id, it) != null })
            if (startsRoute) {
                val progress = progressRepository.startRoute(state.trip.id, day.id, saved)
                mutableProgram.update { it.copy(progress = progress) }
            } else {
                progressRepository.saveDay(state.trip.id, day.id, saved)
                mutableProgram.update { it.copy(progress = it.progress + (day.id to saved)) }
            }
            onSaved()
        }
    }

    private fun persist(write: suspend () -> Unit) {
        val state = program.value
        if (library.value.busy || state.loading || state.saving || state.error == ProgressError.LOAD) return
        mutableProgram.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                write()
                onScheduleChanged()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableProgram.update { it.copy(error = ProgressError.SAVE) }
            } finally {
                mutableProgram.update { it.copy(saving = false) }
            }
        }
    }
}
