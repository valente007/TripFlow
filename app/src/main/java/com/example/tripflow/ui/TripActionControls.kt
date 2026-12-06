package com.example.tripflow.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.tripflow.R
import com.example.tripflow.domain.model.TripAction
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.integration.navigation.ActionResult
import com.example.tripflow.integration.navigation.AndroidActionPlatform
import com.example.tripflow.integration.navigation.TripActions
import kotlinx.coroutines.launch

@Composable
internal fun rememberTripActionHandler(viewModel: TripFlowViewModel): (String, TripAction, TripLocation?) -> Unit {
    val context = LocalContext.current
    val actions = remember(context, viewModel) {
        TripActions(AndroidActionPlatform(context), viewModel::findTripFile)
    }
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<ActionResult>(ActionResult.Opened) }
    var running by remember { mutableStateOf(false) }

    val ride = result as? ActionResult.PrepareRide
    val unavailable = result as? ActionResult.Unavailable
    val message = when (result) {
        ActionResult.Opened -> null
        ActionResult.Copied -> R.string.trip_action_copied
        ActionResult.MissingDetails -> R.string.trip_action_missing_details
        ActionResult.MissingFile -> R.string.trip_action_missing_file
        is ActionResult.Unavailable -> R.string.trip_action_unavailable
        is ActionResult.PrepareRide -> R.string.trip_action_ride_prepare
    }
    if (message != null) {
        AlertDialog(
            onDismissRequest = { result = ActionResult.Opened },
            title = { Text(stringResource(R.string.trip_action_title)) },
            text = { Text(stringResource(message)) },
            confirmButton = {
                when {
                    ride != null -> TextButton(onClick = {
                        val copied = actions.copy(ride.destination)
                        result = if (copied == ActionResult.Copied) {
                            actions.openRide(ride.packageName, ride.website, ride.destination)
                        } else copied
                    }) { Text(stringResource(R.string.trip_action_ride_copy_continue)) }
                    unavailable?.copyText != null -> TextButton(onClick = {
                        result = actions.copy(unavailable.copyText)
                    }) { Text(stringResource(R.string.trip_action_copy)) }
                    unavailable?.website != null -> TextButton(onClick = {
                        result = actions.openLink(unavailable.website)
                    }) { Text(stringResource(R.string.trip_action_website)) }
                    else -> TextButton(onClick = { result = ActionResult.Opened }) {
                        Text(stringResource(R.string.trip_action_close))
                    }
                }
            },
            dismissButton = {
                if (ride != null) {
                    TextButton(onClick = {
                        result = actions.openRide(ride.packageName, ride.website, ride.destination)
                    }) { Text(stringResource(R.string.trip_action_ride_continue)) }
                } else if (unavailable?.copyText != null || unavailable?.website != null) {
                    TextButton(onClick = { result = ActionResult.Opened }) {
                        Text(stringResource(R.string.trip_action_close))
                    }
                }
            },
        )
    }
    return { tripId, action, location ->
        if (!running) {
            running = true
            scope.launch {
                try {
                    result = actions.run(tripId, action, location)
                } finally {
                    running = false
                }
            }
        }
    }
}

@Composable
internal fun TripActionButton(action: TripAction, enabled: Boolean, onClick: () -> Unit) {
    if (action.primary) {
        Button(onClick = onClick, enabled = enabled) { Text(action.label) }
    } else {
        TextButton(onClick = onClick, enabled = enabled) { Text(action.label) }
    }
}
