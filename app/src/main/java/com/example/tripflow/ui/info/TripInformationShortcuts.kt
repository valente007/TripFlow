package com.example.tripflow.ui.info

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripAction
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.integration.notifications.TripReminders
import com.example.tripflow.ui.TripActionButton
import com.example.tripflow.ui.theme.TripSpacing
import com.example.tripflow.ui.theme.TripOutlinedCard

private enum class TripDetails { BOOKINGS, DOCUMENTS }

@Composable
internal fun TripInformationShortcuts(
    trip: Trip,
    reminders: TripReminders,
    enabled: Boolean,
    onTripAction: (String, TripAction, TripLocation?) -> Unit,
) {
    var open by rememberSaveable(trip.id) { mutableStateOf<TripDetails?>(null) }
    val documents = remember(trip) {
        val information = trip.information.flatMap { entry ->
            entry.actions.filter { it.type == ActionType.DOCUMENT }.map { it to null }
        }
        val activities = trip.days.flatMap { day ->
            day.activities.flatMap { activity ->
                activity.actions.filter { it.type == ActionType.DOCUMENT }.map { it to activity.location }
            }
        }
        (information + activities).distinct()
    }
    val includesAssets = remember(trip, documents) {
        trip.coverImage != null || trip.days.any { day -> day.activities.any { it.image != null } } ||
            documents.any { (action, _) -> action.file != null }
    }

    TripOutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(TripSpacing.small)) {
            InformationLink(R.drawable.ic_activity_ticket, stringResource(R.string.info_bookings)) {
                open = TripDetails.BOOKINGS
            }
            HorizontalDivider()
            InformationLink(R.drawable.ic_info_document, stringResource(R.string.info_documents)) {
                open = TripDetails.DOCUMENTS
            }
            HorizontalDivider()
            ReminderSettingsButton(reminders)
            HorizontalDivider()
            Column(Modifier.padding(TripSpacing.card), verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                Text(stringResource(R.string.info_offline), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.info_offline_base))
                if (includesAssets) Text(stringResource(R.string.info_offline_assets))
                Text(stringResource(R.string.info_external_connection), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    val details = open ?: return
    AlertDialog(
        onDismissRequest = { open = null },
        title = {
            Text(stringResource(if (details == TripDetails.BOOKINGS) R.string.info_bookings else R.string.info_documents))
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(TripSpacing.medium),
            ) {
                when (details) {
                    TripDetails.BOOKINGS -> {
                        val bookings = remember(trip) {
                            trip.days.sortedBy { it.date }.flatMap { day ->
                                day.activities.filter { it.fixed }.map { day.date to it }
                            }
                        }
                        if (bookings.isEmpty()) Text(stringResource(R.string.info_no_bookings))
                        bookings.forEach { (date, activity) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val day = date.split('-').reversed().joinToString("/")
                                Text(activity.title, style = MaterialTheme.typography.titleMedium)
                                Text(activity.startTime?.let { stringResource(R.string.info_fixed_time, day, it) } ?: day)
                                activity.location?.let { Text(it.name) }
                                activity.actions.sortedByDescending { it.primary }.forEach { action ->
                                    TripActionButton(action, enabled) {
                                        open = null
                                        onTripAction(trip.id, action, activity.location)
                                    }
                                }
                            }
                        }
                    }
                    TripDetails.DOCUMENTS -> {
                        if (documents.isEmpty()) Text(stringResource(R.string.info_no_documents))
                        documents.forEach { (action, location) ->
                            TripActionButton(action, enabled) {
                                open = null
                                onTripAction(trip.id, action, location)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { open = null }) { Text(stringResource(R.string.trip_action_close)) }
        },
    )
}

@Composable
internal fun InformationLink(@DrawableRes icon: Int, title: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = TripSpacing.touchTarget)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TripSpacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(icon), contentDescription = null)
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Icon(painterResource(R.drawable.ic_day_next), contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}
