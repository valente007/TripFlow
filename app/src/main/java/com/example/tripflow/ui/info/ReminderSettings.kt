package com.example.tripflow.ui.info

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import com.example.tripflow.domain.model.RoadMode
import com.example.tripflow.ui.program.EditorChoice
import com.example.tripflow.integration.notifications.TripReminders
import kotlinx.coroutines.launch

@Composable
internal fun ReminderSettingsButton(reminders: TripReminders) {
    val context = LocalContext.current
    val settings by reminders.settings.collectAsState()
    val allowed by reminders.allowed.collectAsState()
    val scope = rememberCoroutineScope()
    var roadMode by rememberSaveable { mutableStateOf(RoadMode.DRIVING) }
    var open by rememberSaveable { mutableStateOf(false) }
    var testResult by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        scope.launch { reminders.refresh() }
    }

    InformationLink(R.drawable.ic_tab_program, stringResource(R.string.reminder_settings)) {
        open = true
        testResult = null
    }
    if (!open) return

    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.reminder_settings)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReminderToggle(R.string.reminder_enable, settings.enabled) { enabled ->
                    scope.launch { reminders.update { copy(enabled = enabled) } }
                    if (enabled && !allowed && Build.VERSION.SDK_INT >= 33) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                if (settings.enabled) {
                    if (!allowed) {
                        Text(stringResource(R.string.reminder_blocked))
                        if (Build.VERSION.SDK_INT >= 26) {
                            TextButton(onClick = {
                                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                            }) { Text(stringResource(R.string.reminder_android_settings)) }
                        }
                    }
                    ReminderToggle(R.string.reminder_bookings, settings.bookings) {
                        scope.launch { reminders.update { copy(bookings = it) } }
                    }
                    ReminderToggle(R.string.reminder_departures, settings.departures) {
                        scope.launch { reminders.update { copy(departures = it) } }
                    }
                    ReminderToggle(R.string.reminder_nearby, settings.nearby) {
                        scope.launch { reminders.update { copy(nearby = it) } }
                    }
                    if (settings.nearby) {
                        Text(stringResource(R.string.reminder_radius))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(200, 500, 1000).forEach { meters ->
                                FilterChip(
                                    selected = settings.radiusMeters == meters,
                                    onClick = { scope.launch { reminders.update { copy(radiusMeters = meters) } } },
                                    label = { Text(stringResource(R.string.reminder_distance, meters)) },
                                )
                            }
                        }
                    }
                    val modeLabels = mapOf(
                        RoadMode.WALKING to stringResource(R.string.route_mode_walk),
                        RoadMode.CYCLING to stringResource(R.string.route_mode_cycle),
                        RoadMode.MOTORCYCLE to stringResource(R.string.route_mode_motorcycle),
                        RoadMode.DRIVING to stringResource(R.string.route_mode_drive),
                    )
                    EditorChoice(stringResource(R.string.waypoint_radius_setting), roadMode,
                        RoadMode.entries, modeLabels::getValue) { roadMode = it }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val mode = roadMode
                        listOf(null, 100, 200, 500, 1000, 1500, 2000, 5000).forEach { meters ->
                            FilterChip(
                                selected = settings.waypointRadii[mode] == meters,
                                onClick = {
                                    scope.launch {
                                        reminders.update {
                                            copy(waypointRadii = if (meters == null) waypointRadii - mode
                                                else waypointRadii + (mode to meters))
                                        }
                                    }
                                },
                                label = { Text(if (meters == null) stringResource(R.string.waypoint_radius_auto)
                                    else stringResource(R.string.reminder_distance, meters)) },
                            )
                        }
                    }
                    Text(stringResource(R.string.reminder_inexact))
                    TextButton(onClick = { testResult = reminders.sendTest() }, enabled = allowed) {
                        Text(stringResource(R.string.reminder_test))
                    }
                    testResult?.let {
                        Text(stringResource(if (it) R.string.reminder_test_sent else R.string.reminder_blocked))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { open = false }) { Text(stringResource(R.string.trip_action_close)) }
        },
    )
}

@Composable
private fun ReminderToggle(label: Int, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}
