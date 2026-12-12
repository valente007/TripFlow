package com.example.tripflow.data.repository

import com.example.tripflow.domain.model.ActivityProgress
import com.example.tripflow.domain.model.DayStatus

interface ProgressRepository {
    suspend fun load(tripId: String): Map<String, List<ActivityProgress>>
    suspend fun loadDayStatuses(tripId: String): Map<String, DayStatus>
    suspend fun saveProgram(tripId: String, progress: Map<String, List<ActivityProgress>>, statuses: Map<String, DayStatus>)
    suspend fun resetTrip(tripId: String): Map<String, List<ActivityProgress>>
    suspend fun saveDay(tripId: String, dayId: String, progress: List<ActivityProgress>)
    suspend fun startRoute(tripId: String, dayId: String, progress: List<ActivityProgress>): Map<String, List<ActivityProgress>>
}
