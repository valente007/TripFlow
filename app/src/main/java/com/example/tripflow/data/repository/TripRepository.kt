package com.example.tripflow.data.repository

import com.example.tripflow.domain.model.Trip

interface TripRepository {
    fun getActiveTrip(): Trip
}
