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
import com.example.tripflow.domain.model.ProgramAction
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripDay
import com.example.tripflow.domain.model.applyAction
import com.example.tripflow.domain.model.initialDay
import com.example.tripflow.domain.model.program
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TripTab { PROGRAM, NEARBY, INFORMATION }
enum class ProgressError { LOAD, SAVE }
enum class LibraryNotice { IMPORTED, DELETED }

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
            val day = trip.days.firstOrNull { it.id == rememberedDay } ?: trip.initialDay()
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

    fun reloadProgress() {
        val state = program.value
        if (state.loading || state.saving || library.value.busy) return
        mutableProgram.update { it.copy(loading = true, error = null) }
        viewModelScope.launch { loadProgress(state.trip) }
    }

    private suspend fun loadProgress(trip: Trip) {
        try {
            val saved = progressRepository.load(trip.id)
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
        save(day, updated)
    }

    fun addPause() {
        val state = program.value
        val day = state.day ?: return
        val entries = state.entries.map { it.progress }
        save(day, entries + ActivityProgress("pause-${UUID.randomUUID()}", entries.size, addedPause = true))
    }

    private fun save(day: TripDay, updated: List<ActivityProgress>) {
        val state = program.value
        if (library.value.busy || state.loading || state.saving || state.error == ProgressError.LOAD) return
        mutableProgram.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                progressRepository.saveDay(state.trip.id, day.id, updated)
                mutableProgram.update { it.copy(progress = it.progress + (day.id to updated), saving = false) }
                onScheduleChanged()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableProgram.update { it.copy(saving = false, error = ProgressError.SAVE) }
            }
        }
    }
}
