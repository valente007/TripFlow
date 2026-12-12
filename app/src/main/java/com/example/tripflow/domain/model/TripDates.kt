package com.example.tripflow.domain.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal fun Trip.changeDayDate(id: String, date: LocalDate, shiftFollowing: Boolean): Trip? {
    val index = days.indexOfFirst { it.id == id }
    if (index < 0) return null
    val change = ChronoUnit.DAYS.between(LocalDate.parse(days[index].date), date)
    return copy(days = days.mapIndexed { position, day ->
        when {
            position == index -> day.copy(date = date.toString())
            shiftFollowing && position > index -> day.copy(date = LocalDate.parse(day.date).plusDays(change).toString())
            else -> day
        }
    })
}
