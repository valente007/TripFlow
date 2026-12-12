package com.example.tripflow.ui.info

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.pm.PackageInfoCompat
import com.example.tripflow.R
import com.example.tripflow.data.importer.ImportProblem
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.integration.notifications.TripReminders
import com.example.tripflow.ui.LibraryNotice
import com.example.tripflow.ui.TripFlowViewModel
import com.example.tripflow.ui.theme.TripHero
import com.example.tripflow.ui.theme.TripPhoto
import com.example.tripflow.ui.theme.TripSpacing
import com.example.tripflow.ui.theme.TripOutlinedCard
import java.io.File

@Composable
internal fun SettingsScreen(
    viewModel: TripFlowViewModel,
    trip: Trip,
    cover: ImageBitmap?,
    progressBusy: Boolean,
    reminders: TripReminders,
    resetError: Boolean,
    appearanceSettings: @Composable () -> Unit,
) {
    val library by viewModel.library.collectAsState()
    val enabled = !library.busy && !progressBusy
    var draftName by rememberSaveable(trip.id) { mutableStateOf<String?>(null) }
    var pickingCoverFor by rememberSaveable { mutableStateOf<String?>(null) }
    var resetting by rememberSaveable(trip.id) { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var exporting by rememberSaveable { mutableStateOf<String?>(null) }
    val resolver = LocalContext.current.applicationContext.contentResolver
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importTrip { resolver.openInputStream(uri) }
    }

    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.tripflow.trip")) { uri ->
        val id = exporting
        exporting = null
        if (uri != null && id != null) viewModel.exportTrip(id) { resolver.openOutputStream(uri, "wt") }
    }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = pickingCoverFor
        pickingCoverFor = null
        if (uri != null && id != null) viewModel.changeTripCover(id) { resolver.openInputStream(uri) }
    }

    draftName?.let { name ->
        AlertDialog(
            onDismissRequest = { if (enabled) draftName = null },
            title = { Text(stringResource(R.string.trip_edit_name)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                    OutlinedTextField(
                        name, { draftName = it }, singleLine = true,
                        label = { Text(stringResource(R.string.trip_name)) },
                        enabled = enabled,
                    )
                    if (resetError) Text(stringResource(R.string.progress_save_error), color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.renameTrip(trip.id, name) { draftName = null } },
                    enabled = enabled && name.isNotBlank() && name.trim() != trip.name,
                ) { Text(stringResource(R.string.entry_save)) }
            },
            dismissButton = {
                TextButton(onClick = { draftName = null }, enabled = enabled) { Text(stringResource(R.string.entry_cancel)) }
            },
        )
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

    if (resetting) {
        AlertDialog(
            onDismissRequest = { if (enabled) resetting = false },
            title = { Text(stringResource(R.string.reset_trip)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                    Text(stringResource(R.string.reset_trip_confirmation, trip.name))
                    if (resetError) Text(stringResource(R.string.progress_save_error), color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.resetTrip(trip.id) { resetting = false } }, enabled = enabled) {
                    Text(stringResource(R.string.reset_trip))
                }
            },
            dismissButton = {
                TextButton(onClick = { resetting = false }, enabled = enabled) { Text(stringResource(R.string.entry_cancel)) }
            },
        )
    }

    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = TripSpacing.screen, end = TripSpacing.screen, bottom = TripSpacing.screen,
        ),
        verticalArrangement = Arrangement.spacedBy(TripSpacing.medium),
    ) {
        item {
            TripHero(
                stringResource(R.string.tab_settings),
                cover,
                trip.coverImage != null,
                listState,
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
                val colors = MaterialTheme.colorScheme
                val exportEnabled = enabled && library.activeId != null
                OutlinedButton(
                    onClick = {
                        exporting = library.activeId
                        val fileName = trip.name.replace(Regex("[^\\p{L}\\p{N} ._-]"), "-").trim('.', ' ')
                            .ifBlank { "voyage" }
                        exportPicker.launch("$fileName.trip")
                    },
                    enabled = exportEnabled,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.5.dp, if (exportEnabled) colors.primary else colors.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.secondaryContainer,
                        contentColor = colors.onSecondaryContainer,
                    ),
                ) { Text(stringResource(R.string.export_trip)) }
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
                    library.notice == LibraryNotice.IMPORTED && trip.welcomeMessage == null -> R.string.import_success
                    library.notice == LibraryNotice.DELETED -> R.string.delete_trip_success
                    library.notice == LibraryNotice.EXPORTED -> R.string.export_trip_success
                    library.notice == LibraryNotice.EXPORT_FAILED -> R.string.export_trip_failure
                    else -> null
                }
                if (status != null) Text(stringResource(status), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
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
                onReset = if (library.activeId == imported.id) ({ resetting = true }) else null,
            )
        }
        if (!library.busy && library.imported.isEmpty()) item {
            Text(stringResource(R.string.trip_library_empty), style = MaterialTheme.typography.bodyMedium)
        }
        if (library.activeId != null) item {
            Text(stringResource(R.string.active_trip_settings), Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall)
        }
        if (library.activeId != null) item {
            TripOutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(TripSpacing.small)) {
                    ReminderSettingsButton(reminders)
                    HorizontalDivider()
                    TripDatesButton(trip, !enabled, resetError, viewModel::changeDayDate)
                    HorizontalDivider()
                    InformationLink(R.drawable.ic_info_document, stringResource(R.string.trip_edit_name)) {
                        if (enabled) draftName = trip.name
                    }
                    HorizontalDivider()
                    InformationLink(R.drawable.ic_info_import, stringResource(R.string.trip_edit_cover)) {
                        if (enabled) {
                            pickingCoverFor = trip.id
                            coverPicker.launch(arrayOf("image/jpeg", "image/png", "image/webp"))
                        }
                    }
                    if (resetError && draftName == null && !resetting) {
                        Text(stringResource(R.string.progress_save_error), Modifier.padding(TripSpacing.small),
                            color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        item {
            Text(stringResource(R.string.general_settings), Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall)
        }
        item { appearanceSettings() }
        item { AppVersionFooter() }
    }
}

@Composable
private fun AppVersionFooter() {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val packageInfo = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0) }
    val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
    Text(
        stringResource(R.string.app_version_footer, packageInfo.versionName ?: versionCode.toString(), versionCode),
        modifier = Modifier.fillMaxWidth().padding(vertical = TripSpacing.small),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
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
    onReset: (() -> Unit)? = null,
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
            HorizontalDivider()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(
                    onClick = if (active && onReset != null) onReset else onSelect,
                    enabled = enabled,
                    modifier = Modifier.weight(1f, fill = false),
                ) { Text(stringResource(if (active) R.string.reset_trip else R.string.select_trip)) }
                if (onDelete != null) TextButton(
                    onClick = onDelete,
                    enabled = enabled,
                    modifier = Modifier.weight(1f, fill = false),
                ) { Text(stringResource(R.string.delete_trip), color = if (enabled) colors.error else colors.onSurfaceVariant) }
            }
        }
    }
}
