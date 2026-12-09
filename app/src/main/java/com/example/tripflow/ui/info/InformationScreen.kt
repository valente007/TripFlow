package com.example.tripflow.ui.info

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import com.example.tripflow.data.importer.ImportProblem
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripAction
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.integration.notifications.TripReminders
import com.example.tripflow.ui.LibraryNotice
import com.example.tripflow.ui.TripActionButton
import com.example.tripflow.ui.TripFlowViewModel
import com.example.tripflow.ui.theme.TripHero
import com.example.tripflow.ui.theme.rememberTripPhoto
import com.example.tripflow.ui.theme.TripPhoto
import com.example.tripflow.ui.theme.TripSpacing
import com.example.tripflow.ui.theme.TripOutlinedCard
import java.io.File

@Composable
internal fun InformationScreen(
    viewModel: TripFlowViewModel,
    trip: Trip,
    progressBusy: Boolean,
    reminders: TripReminders,
    onTripAction: (String, TripAction, TripLocation?) -> Unit,
    appearanceSettings: (@Composable () -> Unit)? = null,
) {
    val library by viewModel.library.collectAsState()
    val enabled = !library.busy && !progressBusy
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    val resolver = LocalContext.current.applicationContext.contentResolver
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importTrip { resolver.openInputStream(uri) }
    }

    library.imported.firstOrNull { it.id == deleting }?.let { pending ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_trip_title)) },
            text = { Text(stringResource(R.string.delete_trip_confirmation, pending.name)) },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    viewModel.deleteTrip(pending.id)
                }, enabled = enabled) { Text(stringResource(R.string.delete_trip)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel_trip_dialog)) }
            },
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = TripSpacing.screen, end = TripSpacing.screen, bottom = TripSpacing.screen,
        ),
        verticalArrangement = Arrangement.spacedBy(TripSpacing.medium),
    ) {
        item {
            TripHero(
                stringResource(R.string.tab_information),
                rememberTripPhoto(trip.id, trip.coverImage, viewModel::findTripFile),
                trip.coverImage != null,
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                Text(stringResource(R.string.trip_library), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                Button(
                    onClick = { picker.launch(arrayOf("*/*")) },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_info_import), contentDescription = null,
                        modifier = Modifier.padding(end = TripSpacing.small),
                    )
                    Text(stringResource(R.string.import_trip))
                }
                val problem = library.problem
                val status = when {
                    library.busy -> R.string.trip_library_busy
                    problem != null -> when (problem) {
                        ImportProblem.ARCHIVE -> R.string.import_error_archive
                        ImportProblem.LIMIT -> R.string.import_error_limit
                        ImportProblem.VERSION -> R.string.import_error_version
                        ImportProblem.CONTENT -> R.string.import_error_content
                        ImportProblem.REFERENCE -> R.string.import_error_reference
                        ImportProblem.DUPLICATE -> R.string.import_error_duplicate
                        ImportProblem.READ -> R.string.import_error_read
                    }
                    library.notice == LibraryNotice.IMPORTED -> R.string.import_success
                    library.notice == LibraryNotice.DELETED -> R.string.delete_trip_success
                    else -> null
                }
                if (status != null) Text(stringResource(status), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
        item {
            TripCard(
                tripId = null,
                name = stringResource(R.string.demo_trip),
                coverImage = null,
                findFile = viewModel::findTripFile,
                active = library.activeId == null,
                enabled = enabled,
                onSelect = { viewModel.selectTrip(null) },
            )
        }
        items(library.imported, key = { it.id }) { imported ->
            TripCard(
                tripId = imported.id,
                name = imported.name,
                coverImage = imported.coverImage,
                findFile = viewModel::findTripFile,
                active = library.activeId == imported.id,
                enabled = enabled,
                onSelect = { viewModel.selectTrip(imported.id) },
                onDelete = { deleting = imported.id },
            )
        }
        item {
            Text(stringResource(R.string.trip_information), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        }
        item { TripInformationShortcuts(trip, reminders, enabled, onTripAction) }
        if (trip.information.isEmpty()) item { Text(stringResource(R.string.no_information)) }
        items(trip.information) { entry ->
            TripOutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(TripSpacing.card), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(entry.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    Text(entry.text)
                    entry.actions.sortedByDescending { it.primary }.forEach { action ->
                        TripActionButton(action, enabled) { onTripAction(trip.id, action, null) }
                    }
                }
            }
        }
        if (appearanceSettings != null) item { appearanceSettings() }
    }
}

@Composable
private fun TripCard(
    tripId: String?,
    name: String,
    coverImage: String?,
    findFile: suspend (String, String) -> File?,
    active: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    TripOutlinedCard(
        Modifier.fillMaxWidth(),
        containerColor = if (active) colors.primaryContainer else colors.surface,
        emphasized = active,
    ) {
        Column(Modifier.padding(TripSpacing.card), verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(TripSpacing.medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TripPhoto(
                    tripId.orEmpty(), coverImage, findFile,
                    Modifier.size(80.dp).clip(MaterialTheme.shapes.small),
                    maxSide = 400,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                    Text(name, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    if (active) {
                        Row(
                            Modifier.background(colors.surface, MaterialTheme.shapes.medium)
                                .padding(horizontal = TripSpacing.small, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_info_check), contentDescription = null,
                                modifier = Modifier.size(16.dp), tint = colors.primary,
                            )
                            Text(stringResource(R.string.active_trip), color = colors.primary)
                        }
                    }
                }
            }
            if (!active || onDelete != null) {
                HorizontalDivider()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                    if (!active) TextButton(onClick = onSelect, enabled = enabled) {
                        Text(stringResource(R.string.select_trip))
                    }
                    if (onDelete != null) TextButton(onClick = onDelete, enabled = enabled) {
                        Text(stringResource(R.string.delete_trip))
                    }
                }
            }
        }
    }
}
