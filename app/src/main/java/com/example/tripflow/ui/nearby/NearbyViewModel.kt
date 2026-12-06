package com.example.tripflow.ui.nearby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.integration.location.PositionResult
import com.example.tripflow.integration.location.TripLocationProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class NearbyState(val locating: Boolean = false, val position: PositionResult? = null)

internal class NearbyViewModel(
    private val location: TripLocationProvider,
    private val onPositionFound: suspend (Trip, TripLocation) -> Unit = { _, _ -> },
) : ViewModel() {
    private val mutableState = MutableStateFlow(NearbyState())
    val state = mutableState.asStateFlow()
    private var request: Job? = null

    fun locate(trip: Trip) {
        if (request?.isActive == true) return
        mutableState.value = NearbyState(locating = true)
        request = viewModelScope.launch {
            val result = location.currentPosition()
            mutableState.value = NearbyState(position = result)
            if (result is PositionResult.Found) onPositionFound(trip, result.location)
        }
    }

    fun permissionDenied() {
        clearPosition()
        mutableState.value = NearbyState(position = PositionResult.PermissionDenied)
    }

    fun cancelRequest() {
        request?.cancel()
        if (mutableState.value.locating) mutableState.value = NearbyState()
    }

    fun clearPosition() {
        cancelRequest()
        mutableState.value = NearbyState()
    }
}
