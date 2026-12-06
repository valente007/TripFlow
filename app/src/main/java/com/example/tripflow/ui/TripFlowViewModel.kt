package com.example.tripflow.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tripflow.data.repository.ProgressRepository
import com.example.tripflow.data.repository.TripRepository
import com.example.tripflow.domain.model.ActivityProgress
import com.example.tripflow.domain.model.ProgramAction
import com.example.tripflow.domain.model.TripDay
import com.example.tripflow.domain.model.applyAction
import com.example.tripflow.domain.model.initialDay
import com.example.tripflow.domain.model.program
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TripTab { PROGRAM, NEARBY, INFORMATION }
enum class ProgressError { LOAD, SAVE }

data class ProgramState(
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
) : ViewModel() {
    val trip = repository.getActiveTrip()
    val days = trip.days.sortedBy { it.date }
    val selectedTab = savedStateHandle.getStateFlow("selected_tab", TripTab.PROGRAM.name)
    private val mutableProgram = MutableStateFlow(
        ProgramState(days.firstOrNull { it.id == savedStateHandle.get<String>("selected_day") } ?: trip.initialDay()),
    )
    val program = mutableProgram.asStateFlow()

    init {
        reloadProgress()
    }

    fun selectTab(tab: TripTab) {
        savedStateHandle["selected_tab"] = tab.name
    }

    fun selectDay(day: TripDay) {
        savedStateHandle["selected_day"] = day.id
        mutableProgram.update { it.copy(day = day) }
    }

    fun reloadProgress() {
        mutableProgram.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val saved = progressRepository.load(trip.id)
                mutableProgram.update { it.copy(progress = saved, loading = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableProgram.update { it.copy(loading = false, error = ProgressError.LOAD) }
            }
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
        if (state.loading || state.saving || state.error == ProgressError.LOAD) return
        mutableProgram.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                progressRepository.saveDay(trip.id, day.id, updated)
                mutableProgram.update { it.copy(progress = it.progress + (day.id to updated), saving = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableProgram.update { it.copy(saving = false, error = ProgressError.SAVE) }
            }
        }
    }
}
