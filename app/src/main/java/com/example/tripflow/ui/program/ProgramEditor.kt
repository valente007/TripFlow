package com.example.tripflow.ui.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.tripflow.R
import com.example.tripflow.domain.model.ActivityEdit
import com.example.tripflow.domain.model.RoadMode
import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.EntryType
import com.example.tripflow.domain.model.NavigationMode
import com.example.tripflow.domain.model.TripAction
import com.example.tripflow.domain.model.TripActivity
import com.example.tripflow.domain.model.TransferMode
import com.example.tripflow.domain.model.mapLabel
import com.example.tripflow.ui.theme.TripSpacing
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

@Composable
internal fun ProgramEditor(
    initial: ActivityEdit,
    title: String,
    fixed: Boolean,
    types: List<EntryType> = EntryType.entries,
    routes: Map<String, String> = emptyMap(),
    saving: Boolean = false,
    saveError: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (ActivityEdit) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial.title) }
    var comment by rememberSaveable { mutableStateOf(initial.comment) }
    var start by rememberSaveable { mutableStateOf(initial.startTime.orEmpty()) }
    var end by rememberSaveable { mutableStateOf(initial.endTime.orEmpty()) }
    var place by rememberSaveable { mutableStateOf(initial.place) }
    var detailsJson by rememberSaveable { mutableStateOf(initial.details?.let { Json.encodeToString(it) }) }
    val details = remember(detailsJson) { detailsJson?.let { Json.decodeFromString<TripActivity>(it) } }
    var destinationJson by rememberSaveable { mutableStateOf(Json.encodeToString(initial.details?.location.toDraft())) }
    var departureJson by rememberSaveable { mutableStateOf(Json.encodeToString(initial.details?.departure.toDraft())) }
    val destination = remember(destinationJson) { Json.decodeFromString<LocationDraft>(destinationJson) }
    val departure = remember(departureJson) { Json.decodeFromString<LocationDraft>(departureJson) }
    var alert by rememberSaveable { mutableStateOf(initial.details?.alertMeters?.toString().orEmpty()) }
    var distanceInput by rememberSaveable { mutableStateOf(initial.details?.distanceMeters?.let { (it / 1_000.0).toString() }.orEmpty()) }
    val routeMeters = distanceInput.trim().replace(',', '.').toDoubleOrNull()?.times(1_000)
        ?.takeIf { it in 1.0..Int.MAX_VALUE.toDouble() }?.roundToInt()
    val updateDetails = { update: TripActivity -> detailsJson = Json.encodeToString(update) }
    val isTransfer = details?.type == EntryType.TRANSFER
    val snapshot = details?.copy(
        title = name.trim(),
        startTime = start.clean(),
        endTime = end.clean(),
        location = destination.toLocation(),
        departure = if (details.type == EntryType.ROUTE || isTransfer) departure.toLocation() else null,
        transferMode = details.transferMode.takeIf { isTransfer },
        serviceNumber = details.serviceNumber?.clean().takeIf { isTransfer },
        roadMode = details.roadMode.takeIf { details.type == EntryType.ROUTE },
        gpsTracking = details.gpsTracking.takeIf { details.type == EntryType.ROUTE },
        distanceMeters = routeMeters.takeIf { details.type == EntryType.ROUTE },
        alertMeters = if (details.type == EntryType.WAYPOINT) alert.toIntOrNull() else null,
        description = details.description?.clean(),
        practicalInfo = details.practicalInfo?.clean(),
        image = details.image?.clean(),
        actions = details.actions.map {
            it.copy(label = it.label.trim(), url = it.url?.clean(), file = it.file?.clean(),
                provider = it.provider?.clean(), category = it.category?.clean(), value = it.value?.clean())
        },
    )
    val edit = ActivityEdit(
        name.trim(), comment.trim(), start.clean(), end.clean(),
        if (snapshot == null) place.trim() else snapshot.location?.mapLabel().orEmpty(), snapshot,
    )
    val changesFixedTime = fixed && (edit.startTime != initial.startTime || edit.endTime != initial.endTime ||
        snapshot?.fixed == false)
    val valid = edit.isValid() && (snapshot == null || (
        destination.valid && (!isTransfer || departure.valid) &&
            (snapshot.type != EntryType.ROUTE || (departure.valid && (distanceInput.isBlank() || routeMeters != null))) &&
            (snapshot.type != EntryType.WAYPOINT || alert.isBlank() || alert.toIntOrNull() != null) &&
            (snapshot.routeId == initial.details?.routeId || snapshot.routeId == null || snapshot.routeId in routes)
        ))

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(TripSpacing.small),
            ) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.entry_name)) }, singleLine = true)
                OutlinedTextField(start, { start = it }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.entry_start)) }, singleLine = true)
                OutlinedTextField(end, { end = it }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.entry_end)) }, singleLine = true)
                if (details == null) {
                    EditorField(place, { place = it }, R.string.entry_place)
                } else {
                    val availableTypes = (types + details.type).distinct()
                    val typeLabels = availableTypes.associateWith { stringResource(it.editorLabel()) }
                    EditorChoice(stringResource(R.string.entry_type), details.type, availableTypes,
                        { typeLabels.getValue(it) }) { type ->
                        updateDetails(details.copy(type = type, routeId = details.routeId.takeUnless { type == EntryType.ROUTE }))
                    }
                    if (details.type != EntryType.ROUTE && (routes.isNotEmpty() || details.routeId != null)) {
                        val defaultRoute = stringResource(R.string.entry_route_auto)
                        val unknownRoute = stringResource(R.string.entry_route_unavailable)
                        val routeIds = (listOf<String?>(null) + routes.keys + listOfNotNull(details.routeId)).distinct()
                        EditorChoice(stringResource(R.string.entry_route), details.routeId, routeIds,
                            { if (it == null) defaultRoute else routes[it] ?: unknownRoute }) {
                            updateDetails(details.copy(routeId = it))
                        }
                    }
                    EditorField(details.description.orEmpty(), { updateDetails(details.copy(description = it)) },
                        R.string.entry_description, multiline = true)
                    EditorField(details.practicalInfo.orEmpty(), { updateDetails(details.copy(practicalInfo = it)) },
                        R.string.entry_practical_info, multiline = true)
                    LocationFields(
                        if (details.type == EntryType.ROUTE || isTransfer) R.string.entry_destination else R.string.entry_place,
                        destination,
                    ) { destinationJson = Json.encodeToString(it) }
                    if (details.type == EntryType.ROUTE) {
                        val modes = listOf<RoadMode?>(null) + RoadMode.entries
                        val labels = mapOf(
                            null to stringResource(R.string.waypoint_radius_auto),
                            RoadMode.WALKING to stringResource(R.string.route_mode_walk),
                            RoadMode.CYCLING to stringResource(R.string.route_mode_cycle),
                            RoadMode.MOTORCYCLE to stringResource(R.string.route_mode_motorcycle),
                            RoadMode.DRIVING to stringResource(R.string.route_mode_drive),
                        )
                        EditorChoice(stringResource(R.string.route_mode_title), details.roadMode, modes, labels::getValue) {
                            updateDetails(details.copy(roadMode = it))
                        }
                        val trackingLabels = mapOf(
                            null to stringResource(R.string.route_gps_default),
                            true to stringResource(R.string.route_gps_enabled),
                            false to stringResource(R.string.route_gps_disabled),
                        )
                        EditorChoice(
                            stringResource(R.string.route_gps), details.gpsTracking,
                            trackingLabels.keys.toList(), trackingLabels::getValue,
                        ) { updateDetails(details.copy(gpsTracking = it)) }
                        EditorField(distanceInput, { distanceInput = it }, R.string.entry_route_distance_km)
                        LocationFields(R.string.entry_departure, departure) { departureJson = Json.encodeToString(it) }
                    }
                    if (isTransfer) {
                        val labels = mapOf(
                            TransferMode.TRAIN to stringResource(R.string.transfer_train),
                            TransferMode.BUS to stringResource(R.string.transfer_bus),
                            TransferMode.BOAT to stringResource(R.string.transfer_boat),
                            TransferMode.PLANE to stringResource(R.string.transfer_plane),
                            TransferMode.TAXI to stringResource(R.string.transfer_taxi),
                        )
                        val chooseMode = stringResource(R.string.transfer_choose_mode)
                        EditorChoice(
                            stringResource(R.string.transfer_mode), details.transferMode,
                            TransferMode.entries, { labels[it] ?: chooseMode },
                        ) { updateDetails(details.copy(transferMode = it)) }
                        EditorField(details.serviceNumber.orEmpty(), { updateDetails(details.copy(serviceNumber = it)) },
                            R.string.transfer_service_number)
                        LocationFields(R.string.entry_departure, departure) { departureJson = Json.encodeToString(it) }
                    }
                    if (details.type == EntryType.WAYPOINT) {
                        EditorField(alert, { alert = it }, R.string.entry_alert_meters)
                    }
                    EditorField(details.image.orEmpty(), { updateDetails(details.copy(image = it)) }, R.string.entry_image)
                    EditorCheck(R.string.fixed_activity, details.fixed) { updateDetails(details.copy(fixed = it)) }
                    EditorCheck(R.string.entry_optional, details.optional) { updateDetails(details.copy(optional = it)) }
                    ActionFields(details.actions) { updateDetails(details.copy(actions = it)) }
                }
                OutlinedTextField(comment, { comment = it }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.entry_comment)) }, minLines = 2)
                if (!valid) Text(stringResource(if (details == null) R.string.entry_invalid else R.string.entry_details_invalid))
                if (changesFixedTime) Text(stringResource(R.string.entry_fixed_change))
                if (saveError && !saving) Text(stringResource(R.string.entry_save_failed), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(enabled = valid && !saving, onClick = { onSave(edit) }) {
                Text(stringResource(when {
                    saving -> R.string.progress_saving
                    changesFixedTime -> R.string.entry_confirm_time
                    else -> R.string.entry_save
                }))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.entry_cancel)) } },
    )
}

@Composable
private fun ActionFields(actions: List<TripAction>, onChange: (List<TripAction>) -> Unit) {
    val actionNames = ActionType.entries.associateWith { stringResource(it.actionEditorLabel()) }
    val noMode = stringResource(R.string.entry_route_auto)
    val modeNames = NavigationMode.entries.associateWith { stringResource(it.navigationEditorLabel()) }
    Text(stringResource(R.string.entry_actions), style = MaterialTheme.typography.titleMedium)
    actions.forEachIndexed { index, action ->
        val update = { value: TripAction -> onChange(actions.toMutableList().apply { set(index, value) }) }
        EditorChoice(stringResource(R.string.entry_action_type), action.type, ActionType.entries,
            { actionNames.getValue(it) }) { type ->
            update(action.copy(type = type, file = action.file.takeIf {
                type == ActionType.GPX_NAVIGATION || type == ActionType.DOCUMENT
            }))
        }
        EditorField(action.label, { update(action.copy(label = it)) }, R.string.entry_name)
        EditorField(action.url.orEmpty(), { update(action.copy(url = it)) }, R.string.entry_url)
        if (action.type == ActionType.GPX_NAVIGATION || action.type == ActionType.DOCUMENT) {
            EditorField(action.file.orEmpty(), { update(action.copy(file = it)) }, R.string.entry_asset_file)
        }
        if (action.type in listOf(ActionType.NAVIGATION, ActionType.RIDE_HAILING, ActionType.MESSAGE)) {
            EditorField(action.provider.orEmpty(), { update(action.copy(provider = it)) }, R.string.entry_provider)
        }
        if (action.type == ActionType.NAVIGATION) {
            EditorChoice(stringResource(R.string.entry_navigation_mode), action.mode,
                listOf<NavigationMode?>(null) + NavigationMode.entries,
                { mode -> mode?.let { modeNames.getValue(it) } ?: noMode }) { update(action.copy(mode = it)) }
        }
        if (action.type == ActionType.NEARBY_SEARCH) {
            EditorField(action.category.orEmpty(), { update(action.copy(category = it)) }, R.string.entry_category)
        }
        if (action.type in listOf(ActionType.NAVIGATION, ActionType.PHONE, ActionType.MESSAGE, ActionType.COPY_ADDRESS,
                ActionType.NEARBY_SEARCH, ActionType.MAP_POINT)) {
            EditorField(action.value.orEmpty(), { update(action.copy(value = it)) }, R.string.entry_action_value)
        }
        EditorCheck(R.string.entry_primary_action, action.primary) { primary ->
            onChange(actions.mapIndexed { i, existing ->
                if (i == index) existing.copy(primary = primary) else if (primary) existing.copy(primary = false) else existing
            })
        }
        TextButton(onClick = { onChange(actions.filterIndexed { i, _ -> i != index }) }) {
            Text(stringResource(R.string.entry_remove_action))
        }
    }
    TextButton(onClick = { onChange(actions + TripAction(ActionType.WEBSITE, "")) }) {
        Text(stringResource(R.string.entry_add_action))
    }
}
