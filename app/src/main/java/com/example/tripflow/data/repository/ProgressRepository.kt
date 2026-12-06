package com.example.tripflow.data.repository

import com.example.tripflow.domain.model.ActivityProgress

interface ProgressRepository {
    suspend fun load(tripId: String): Map<String, List<ActivityProgress>>
    suspend fun saveDay(tripId: String, dayId: String, progress: List<ActivityProgress>)
}
