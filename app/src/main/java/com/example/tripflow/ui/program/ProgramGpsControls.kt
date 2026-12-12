package com.example.tripflow.ui.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import com.example.tripflow.integration.location.PositionResult

@Composable
internal fun ProgramGpsControls(
    automatic: Boolean,
    permission: Boolean,
    tracking: RoadTracking?,
    enabled: Boolean,
    onAutomaticChange: (Boolean) -> Unit,
    onPermission: () -> Unit,
    dayPaused: Boolean,
    onCalculate: () -> Unit,
) {
    val active = tracking?.activeRouteId != null
    val following = active || tracking?.watchingDayDestination == true
    val manual = tracking?.manualResult
    val label = when {
        !automatic -> R.string.gps_automatic_off
        dayPaused -> R.string.gps_day_paused
        !following -> R.string.gps_waiting_route
        !permission -> R.string.gps_permission_required
        tracking?.positionResult == PositionResult.Disabled -> R.string.gps_system_disabled
        tracking?.positionResult == PositionResult.PermissionDenied -> R.string.gps_permission_required
        tracking?.positionResult == PositionResult.Unavailable -> R.string.gps_manual_unavailable
        tracking?.positionResult !is PositionResult.Found -> R.string.gps_waiting_fix
        tracking.paused -> R.string.gps_automatic_paused
        else -> R.string.gps_automatic_on
    }
    val switchLabel = stringResource(R.string.gps_automatic_switch)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(label),
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.labelLarge,
        )
        Switch(
            checked = automatic,
            onCheckedChange = onAutomaticChange,
            modifier = Modifier.semantics { contentDescription = switchLabel },
            enabled = enabled,
        )
    }
    if (automatic && following && !permission) {
        TextButton(onClick = onPermission, enabled = enabled) {
            Text(stringResource(R.string.enable_route_location))
        }
    }
    if (!automatic) {
        TextButton(
            onClick = onCalculate,
            enabled = enabled && !dayPaused && active && tracking?.routeLength != null && manual != ManualProgress.LOCATING,
        ) { Text(stringResource(R.string.gps_calculate_progress)) }
        val message = when {
            dayPaused -> R.string.gps_day_paused
            !active -> R.string.gps_manual_needs_route
            tracking?.routeLength == null -> R.string.gps_manual_no_trace
            manual == ManualProgress.LOCATING -> R.string.gps_waiting_fix
            manual == ManualProgress.UPDATED -> R.string.gps_manual_updated
            manual == ManualProgress.OFF_TRACE -> R.string.gps_manual_off_trace
            manual == ManualProgress.GPS_DISABLED -> R.string.gps_system_disabled
            manual == ManualProgress.UNAVAILABLE -> R.string.gps_manual_unavailable
            else -> null
        }
        message?.let {
            Text(
                stringResource(it),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
