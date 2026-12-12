package com.example.tripflow.ui.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.tripflow.R
import com.example.tripflow.domain.model.EntryType
import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.NavigationMode
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.ui.theme.TripSpacing
import kotlinx.serialization.Serializable

@Serializable
internal data class LocationDraft(
    val name: String = "",
    val localName: String = "",
    val address: String = "",
    val latitude: String = "",
    val longitude: String = "",
) {
    val valid: Boolean
        get() = if (name.isBlank()) listOf(localName, address, latitude, longitude).all { it.isBlank() }
        else (latitude.isBlank() && longitude.isBlank()) ||
            (latitude.coordinate()?.let { it in -90.0..90.0 } == true &&
                longitude.coordinate()?.let { it in -180.0..180.0 } == true)

    fun toLocation(): TripLocation? = name.clean()?.let {
        TripLocation(it, localName.clean(), address.clean(), latitude.coordinate(), longitude.coordinate())
    }

    private fun String.coordinate() = trim().replace(',', '.').toDoubleOrNull()
}

internal fun TripLocation?.toDraft() = if (this == null) LocationDraft() else LocationDraft(
    name, localName.orEmpty(), address.orEmpty(), latitude?.toString().orEmpty(), longitude?.toString().orEmpty(),
)

internal fun String.clean(): String? = trim().takeIf(String::isNotEmpty)

@Composable
internal fun EditorField(value: String, onChange: (String) -> Unit, label: Int, multiline: Boolean = false) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) },
        singleLine = !multiline,
        minLines = if (multiline) 2 else 1,
    )
}

@Composable
internal fun <T> EditorChoice(label: String, current: T, options: List<T>, name: (T) -> String, onChange: (T) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        Text(label)
        TextButton(onClick = { open = true }, enabled = options.size > 1) { Text(name(current)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(name(option)) }, onClick = {
                    open = false
                    onChange(option)
                })
            }
        }
    }
}

@Composable
internal fun EditorCheck(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onChange)
        Text(stringResource(label))
    }
}

@Composable
internal fun LocationFields(title: Int, value: LocationDraft, onChange: (LocationDraft) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
        Text(stringResource(title))
        EditorField(value.name, { onChange(value.copy(name = it)) }, R.string.entry_location_name)
        EditorField(value.localName, { onChange(value.copy(localName = it)) }, R.string.entry_local_name)
        EditorField(value.address, { onChange(value.copy(address = it)) }, R.string.entry_address)
        EditorField(value.latitude, { onChange(value.copy(latitude = it)) }, R.string.entry_latitude)
        EditorField(value.longitude, { onChange(value.copy(longitude = it)) }, R.string.entry_longitude)
    }
}

internal fun EntryType.editorLabel(): Int = when (this) {
    EntryType.ACTIVITY -> R.string.entry_type_activity
    EntryType.ROUTE -> R.string.entry_type_route
    EntryType.WAYPOINT -> R.string.entry_type_waypoint
    EntryType.PAUSE -> R.string.entry_type_pause
    EntryType.LODGING -> R.string.entry_type_lodging
    EntryType.TRANSFER -> R.string.entry_type_transfer
}

internal fun ActionType.actionEditorLabel(): Int = when (this) {
    ActionType.NAVIGATION -> R.string.entry_map
    ActionType.MAP_POINT -> R.string.show_point_map
    ActionType.GPX_NAVIGATION -> R.string.open_route_gpx
    ActionType.RIDE_HAILING -> R.string.entry_action_ride
    ActionType.WEBSITE -> R.string.entry_action_site
    ActionType.NEARBY_SEARCH -> R.string.entry_action_nearby
    ActionType.DOCUMENT -> R.string.entry_action_document
    ActionType.PHONE -> R.string.entry_action_phone
    ActionType.MESSAGE -> R.string.entry_action_message
    ActionType.COPY_ADDRESS -> R.string.entry_action_copy
}

internal fun NavigationMode.navigationEditorLabel(): Int = when (this) {
    NavigationMode.WALKING -> R.string.entry_mode_walk
    NavigationMode.CYCLING -> R.string.entry_mode_bike
    NavigationMode.DRIVING -> R.string.entry_mode_car
    NavigationMode.TRANSIT -> R.string.entry_mode_transit
    NavigationMode.MOTORCYCLE -> R.string.entry_mode_motorcycle
}
