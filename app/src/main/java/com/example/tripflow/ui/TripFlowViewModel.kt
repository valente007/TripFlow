package com.example.tripflow.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tripflow.data.importer.ImportProblem
import com.example.tripflow.data.importer.TripImportException
import com.example.tripflow.data.repository.ImportedTripSummary
import com.example.tripflow.data.repository.ProgressRepository
import com.example.tripflow.data.local.TripPreferences
import com.example.tripflow.domain.model.changeDayDate
import java.time.LocalDate
import com.example.tripflow.data.repository.TripLibrary
import com.example.tripflow.data.repository.TripLibrarySnapshot
import com.example.tripflow.domain.model.ActivityProgress
import com.example.tripflow.domain.model.ActivityStatus
import com.example.tripflow.domain.model.DayStatus
import com.example.tripflow.domain.model.canRecordVisit
import com.example.tripflow.domain.model.currentStatus
import com.example.tripflow.domain.model.dayDestination
import com.example.tripflow.domain.model.ActivityEdit
import com.example.tripflow.domain.model.TripActivity
import com.example.tripflow.domain.model.TileDirection
import com.example.tripflow.domain.model.moveTile
import com.example.tripflow.domain.model.TripType
import com.example.tripflow.domain.model.usesGpsTracking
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
    val followedDayId: String? = null,
    val dayStatuses: Map<String, DayStatus> = emptyMap(),
    val loading: Boolean = true,
    val saving: Boolean = false,
    val error: ProgressError? = null,
) {
    val entries get() = day?.program(progress[day.id].orEmpty()).orEmpty()
    val roadTrip get() = trip.type == TripType.ROADTRIP
    val openDay get() = trip.days.firstOrNull {
        dayStatus(it) in listOf(DayStatus.IN_PROGRESS, DayStatus.PAUSED)
    }
    val activeDay get() = openDay?.takeIf { dayStatus(it) == DayStatus.IN_PROGRESS }

    fun dayStatus(day: TripDay): DayStatus =
        day.currentStatus(progress[day.id].orEmpty(), dayStatuses[day.id], day.id == followedDayId)
    internal fun completedDayRows(day: TripDay): List<ActivityProgress> {
        val saved = progress[day.id].orEmpty()
        return day.program(saved).map { it.progress.copy(status = ActivityStatus.COMPLETED) } +
            saved.filter { it.deleted }
    }
}
class TripFlowViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val progressRepository: ProgressRepository,
    private val tripLibrary: TripLibrary,
    private val tripPreferences: TripPreferences,
    private val onScheduleChanged: suspend () -> Unit = {},
) : ViewModel() {
    private val emptyTrip = Trip("", "", "", "UTC", emptyList(), emptyList(), emptyList())
    val welcomeTripId = savedStateHandle.getStateFlow<String?>("welcome_trip_id", null)
    private val mutableLibrary = MutableStateFlow(LibraryState())
    val library = mutableLibrary.asStateFlow()
    val selectedTab = savedStateHandle.getStateFlow("selected_tab", TripTab.PROGRAM.name)
    private val mutableProgram = MutableStateFlow(
        ProgramState(emptyTrip, null),
    )
    val program = mutableProgram.asStateFlow()
    private var lastLocalDate: String? = null

    init {
        viewModelScope.launch {
            try {
                applyLibrary(tripLibrary.load())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableLibrary.update { it.copy(problem = ImportProblem.READ) }
                mutableProgram.value = ProgramState(emptyTrip, null, loading = false)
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

    fun deleteTrip(id: String) = changeLibrary(LibraryNotice.DELETED) {
        tripLibrary.delete(id).also { tripPreferences.clear(id) }
    }

    internal suspend fun findTripFile(tripId: String, path: String) = tripPreferences.findCover(tripId, path) ?: tripLibrary.findFile(tripId, path)

    private fun changeLibrary(notice: LibraryNotice? = null, operation: suspend () -> TripLibrarySnapshot) {
        if (library.value.busy || program.value.saving || program.value.loading) return
        mutableLibrary.update { it.copy(busy = true, problem = null, notice = null) }
        viewModelScope.launch {
            try {
                val snapshot = operation()
                applyLibrary(snapshot)
                if (notice == LibraryNotice.IMPORTED && snapshot.active?.welcomeMessage != null) {
                    savedStateHandle["welcome_trip_id"] = snapshot.active.id
                    selectTab(TripTab.SETTINGS)
                } else if (snapshot.active?.id != welcomeTripId.value) {
                    savedStateHandle["welcome_trip_id"] = null
                }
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
        val trip = snapshot.active?.let(tripPreferences::apply)
        val current = program.value
        if (trip == null) {
            mutableProgram.value = ProgramState(emptyTrip, null, loading = false)
            selectTab(TripTab.SETTINGS)
        } else if (current.trip.id != trip.id || current.loading) {
            val rememberedDay = savedStateHandle.get<String>("selected_day")
                ?.takeIf { savedStateHandle.get<String>("selected_trip") == trip.id }
            lastLocalDate = trip.localDate()
            val day = trip.days.firstOrNull { it.date == lastLocalDate }
                ?: trip.days.firstOrNull { it.id == rememberedDay } ?: trip.initialDay()
            mutableProgram.value = ProgramState(trip, day, followedDayId = tripPreferences.followedDay(trip.id))
            loadProgress(trip)
        }
        mutableLibrary.update { it.copy(imported = snapshot.imported.map(tripPreferences::apply), activeId = snapshot.active?.id) }
    }


    internal fun openWelcomedTrip(tripId: String) {
        if (library.value.activeId != tripId || welcomeTripId.value != tripId) return
        savedStateHandle["welcome_trip_id"] = null
        selectTab(TripTab.PROGRAM)
    }
    internal fun renameTrip(tripId: String, name: String, onSaved: () -> Unit) {
        val title = name.trim().takeIf { it.isNotEmpty() } ?: return
        if (program.value.trip.id != tripId) return
        persist {
            tripPreferences.rename(tripId, title)
            mutableProgram.update { it.copy(trip = it.trip.copy(name = title)) }
            mutableLibrary.update { state -> state.copy(imported = state.imported.map(tripPreferences::apply)) }
            onSaved()
        }
    }

    internal fun changeTripCover(tripId: String, open: () -> InputStream?) {
        if (program.value.trip.id != tripId) return
        persist {
            val path = tripPreferences.saveCover(tripId, open)
            mutableProgram.update { it.copy(trip = it.trip.copy(coverImage = path)) }
            mutableLibrary.update { state -> state.copy(imported = state.imported.map(tripPreferences::apply)) }
        }
    }

    internal fun changeDayDate(id: String, date: LocalDate, shiftFollowing: Boolean, onSaved: () -> Unit) {
        val state = program.value
        val updated = state.trip.changeDayDate(id, date, shiftFollowing) ?: return
        persist {
            tripPreferences.saveDates(updated)
            mutableProgram.update { current ->
                current.copy(trip = updated, day = updated.days.firstOrNull { it.id == current.day?.id })
            }
            onSaved()
        }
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
        if (library.value.activeId == null) return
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
            if (running.size > 1) {
                val (dayId, routeId) = running.firstOrNull { it.first == program.value.day?.id } ?: running.first()
                val otherRoutes = running.filter { it.first == dayId && it.second != routeId }.map { it.second }.toSet()
                val rows = saved[dayId].orEmpty().map {
                    if (it.activityId in otherRoutes) it.copy(status = ActivityStatus.COMPLETED)
                    else it
                }
                saved = progressRepository.startRoute(trip.id, dayId, rows)
                tripPreferences.followDay(trip.id, dayId)
            }
            val loaded = program.value.copy(
                progress = saved,
                followedDayId = tripPreferences.followedDay(trip.id),
                dayStatuses = progressRepository.loadDayStatuses(trip.id),
            )
            val finished = trip.days.filter { loaded.dayStatus(it) == DayStatus.FINISHED }
            val repaired = finished.mapNotNull { day ->
                val rows = loaded.completedDayRows(day)
                val previous = saved[day.id].orEmpty()
                if (rows.size != previous.size || rows.toSet() != previous.toSet()) day.id to rows else null
            }.toMap()
            val explicit = finished.filter { loaded.dayStatuses[it.id] != DayStatus.FINISHED }
                .associate { it.id to DayStatus.FINISHED }
            if (repaired.isNotEmpty() || explicit.isNotEmpty()) {
                progressRepository.saveProgram(trip.id, repaired, explicit)
            }
            mutableProgram.update {
                it.copy(
                    progress = saved + repaired,
                    followedDayId = loaded.followedDayId,
                    dayStatuses = loaded.dayStatuses + explicit,
                    loading = false,
                )
            }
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
        if (state.dayStatus(day) == DayStatus.FINISHED && action == ProgramAction.RESET) {
            val completedStep = state.entries.any {
                it.activity.id == activityId && it.type != EntryType.ROUTE &&
                    it.progress.status == ActivityStatus.COMPLETED
            }
            if (!completedStep || state.openDay != null) return
            val reopenedStatus = if (state.entries.dayDestination()?.activity?.id == activityId) {
                DayStatus.IN_PROGRESS
            } else DayStatus.PAUSED
            saveDayChanges(mapOf(day.id to reopenedStatus), mapOf(day.id to updated))
            return
        }
        val startsRoute = action == ProgramAction.START && state.entries.any {
            it.activity.id == activityId && it.type == EntryType.ROUTE
        }
        if (startsRoute) {
            if (state.openDay?.id?.let { it != day.id } == true ||
                state.dayStatus(day) in listOf(DayStatus.PAUSED, DayStatus.FINISHED)
            ) return
            saveDayChanges(mapOf(day.id to DayStatus.IN_PROGRESS), mapOf(day.id to updated))
        } else save(day, updated)
    }

    fun resetTrip(tripId: String, onSaved: () -> Unit) {
        if (program.value.trip.id != tripId) return
        persist {
            val progress = progressRepository.resetTrip(tripId)
            tripPreferences.followDay(tripId, null)
            mutableProgram.update { it.copy(progress = progress, followedDayId = null, dayStatuses = emptyMap()) }
            onSaved()
        }
    }

    internal fun finishTrackedRoute(tripId: String, dayId: String, id: String) {
        val state = program.value
        if (state.trip.id != tripId) return
        val day = state.activeDay?.takeIf { it.id == dayId } ?: return
        val entries = day.program(state.progress[dayId].orEmpty())
        if (entries.none {
            it.activity.id == id && it.progress.status == ActivityStatus.IN_PROGRESS &&
                it.activity.usesGpsTracking(state.trip.type)
        }) return
        val updated = entries.applyAction(id, ProgramAction.FINISH) ?: return
        save(day, updated)
    }

    internal fun startDay(previousDay: Pair<String, DayStatus>? = null, onSaved: () -> Unit = {}) {
        val state = program.value
        val day = state.day ?: return
        if (state.dayStatus(day) != DayStatus.UPCOMING) return
        val previous = state.openDay?.takeIf { it.id != day.id }
        if (previous?.id != previousDay?.first) return

        val statuses = mutableMapOf(day.id to DayStatus.IN_PROGRESS)
        val changes = mutableMapOf<String, List<ActivityProgress>>()
        if (previous != null && previousDay != null) {
            val resolution = previousDay.second
            if (resolution != DayStatus.FINISHED && resolution != DayStatus.UPCOMING) return
            statuses[previous.id] = resolution
            if (resolution == DayStatus.UPCOMING) changes[previous.id] = state.resetRows(previous)
        }
        val nested = state.entries.routeParents()
        val firstTile = state.entries.firstOrNull {
            it.activity.id !in nested && it.progress.status != ActivityStatus.SKIPPED
        }
        if (firstTile?.type == EntryType.ROUTE) {
            state.entries.applyAction(firstTile.activity.id, ProgramAction.START)?.let { changes[day.id] = it }
        }
        saveDayChanges(statuses, changes, onSaved)
    }

    internal fun changeDayStatus(status: DayStatus) {
        val state = program.value
        val day = state.openDay?.takeIf { it.id == state.day?.id } ?: return
        val current = state.dayStatus(day)
        when {
            current == DayStatus.IN_PROGRESS && status == DayStatus.PAUSED ->
                saveDayChanges(mapOf(day.id to status))
            current == DayStatus.PAUSED && status == DayStatus.IN_PROGRESS ->
                saveDayChanges(mapOf(day.id to status))
            current == DayStatus.IN_PROGRESS && status == DayStatus.FINISHED ->
                saveDayChanges(mapOf(day.id to status))
        }
    }

    internal fun finishDayFromReminder(tripId: String, dayId: String) {
        val state = program.value
        if (state.trip.id != tripId || state.activeDay?.id != dayId) return
        saveDayChanges(mapOf(dayId to DayStatus.FINISHED))
    }
    fun resetDay() {
        val state = program.value
        val day = state.day ?: return
        saveDayChanges(mapOf(day.id to DayStatus.UPCOMING), mapOf(day.id to state.resetRows(day)))
    }

    private fun ProgramState.resetRows(day: TripDay) =
        day.program(progress[day.id].orEmpty()).map { it.progress.copy(status = ActivityStatus.UPCOMING) }

    private fun saveDayChanges(
        statuses: Map<String, DayStatus>,
        changes: Map<String, List<ActivityProgress>> = emptyMap(),
        onSaved: () -> Unit = {},
        assets: List<String> = emptyList(),
    ) {
        val state = program.value
        val rows = changes.mapValues { (day, updated) -> updated + state.progress[day].orEmpty().filter { it.deleted } }
        val proposed = state.copy(progress = state.progress + rows, dayStatuses = state.dayStatuses + statuses)
        val affected = rows.keys + statuses.keys
        val finished = state.trip.days.filter { it.id in affected && proposed.dayStatus(it) == DayStatus.FINISHED }
        val finalRows = rows + finished.associate { it.id to proposed.completedDayRows(it) }
        val finalStatuses = statuses + finished.associate { it.id to DayStatus.FINISHED }
        persist {
            check(assets.all { findTripFile(state.trip.id, it) != null })
            progressRepository.saveProgram(state.trip.id, finalRows, finalStatuses)
            mutableProgram.update { it.copy(progress = it.progress + finalRows, dayStatuses = it.dayStatuses + finalStatuses) }
            onSaved()
        }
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
        assets: List<String> = emptyList(),
        onSaved: () -> Unit = {},
    ) {
        saveDayChanges(emptyMap(), mapOf(day.id to updated), onSaved, assets)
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
