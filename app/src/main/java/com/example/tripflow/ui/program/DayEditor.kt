package com.example.tripflow.ui.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import com.example.tripflow.domain.model.EntryType
import com.example.tripflow.domain.model.ProgramEntry
import com.example.tripflow.domain.model.TileDirection
import com.example.tripflow.ui.theme.TripOutlinedCard
import com.example.tripflow.ui.theme.TripSpacing

@Composable
internal fun EditableDayGroup(
    root: ProgramEntry,
    stops: List<ProgramEntry>,
    selectedId: String?,
    enabled: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onSelect: (String) -> Unit,
    onMove: (TileDirection) -> Unit,
) {
    val rootSelected = root.activity.id == selectedId
    val isRoute = root.type == EntryType.ROUTE
    val colors = MaterialTheme.colorScheme
    Column {
        if (rootSelected) MoveTileButton(TileDirection.UP, enabled && canMoveUp, onMove, Modifier.align(Alignment.CenterHorizontally))
        TripOutlinedCard(
            Modifier.fillMaxWidth(),
            containerColor = if (isRoute || rootSelected) colors.secondaryContainer else colors.surface,
            emphasized = isRoute || rootSelected,
        ) {
            EditableTileTitle(root, rootSelected, enabled, onSelect)
            if (!rootSelected && stops.isNotEmpty()) {
                Column(
                    Modifier.padding(start = 24.dp, end = TripSpacing.small, bottom = TripSpacing.small),
                    verticalArrangement = Arrangement.spacedBy(TripSpacing.small),
                ) {
                    stops.forEach { stop ->
                        val selected = stop.activity.id == selectedId
                        Column {
                            if (selected) MoveTileButton(
                                TileDirection.UP, enabled && canMoveUp, onMove, Modifier.align(Alignment.CenterHorizontally),
                            )
                            TripOutlinedCard(
                                Modifier.fillMaxWidth(),
                                containerColor = if (selected) colors.primaryContainer else colors.surface,
                                emphasized = selected,
                            ) { EditableTileTitle(stop, selected, enabled, onSelect) }
                            if (selected) MoveTileButton(
                                TileDirection.DOWN, enabled && canMoveDown, onMove, Modifier.align(Alignment.CenterHorizontally),
                            )
                        }
                    }
                }
            }
        }
        if (rootSelected) MoveTileButton(TileDirection.DOWN, enabled && canMoveDown, onMove, Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun EditableTileTitle(entry: ProgramEntry, selected: Boolean, enabled: Boolean, onSelect: (String) -> Unit) {
    Column(
        Modifier.fillMaxWidth().selectable(selected, enabled = enabled, onClick = { onSelect(entry.activity.id) })
            .padding(TripSpacing.medium),
    ) {
        val title = if (entry.activity.title.isBlank() && entry.progress.addedPause) {
            stringResource(R.string.added_pause)
        } else entry.activity.title
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(stringResource(entry.type.editorLabel()), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun MoveTileButton(
    direction: TileDirection,
    enabled: Boolean,
    onMove: (TileDirection) -> Unit,
    modifier: Modifier,
) {
    val up = direction == TileDirection.UP
    IconButton(onClick = { onMove(direction) }, modifier = modifier, enabled = enabled) {
        Icon(
            painterResource(R.drawable.ic_day_next),
            stringResource(if (up) R.string.move_tile_up else R.string.move_tile_down),
            Modifier.rotate(if (up) -90f else 90f),
        )
    }
}

@Composable
internal fun AddDayTileDialog(
    roadTrip: Boolean,
    saving: Boolean,
    saveError: Boolean,
    onDismiss: () -> Unit,
    onAdd: (EntryType, String) -> Unit,
) {
    var type by rememberSaveable { mutableStateOf(EntryType.ACTIVITY) }
    var title by rememberSaveable { mutableStateOf("") }
    val types = EntryType.entries.filter { roadTrip || it != EntryType.WAYPOINT }
    val labels = types.associateWith { stringResource(it.editorLabel()) }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(R.string.add_day_tile)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                EditorChoice(stringResource(R.string.entry_type), type, types, { labels.getValue(it) }) { type = it }
                OutlinedTextField(
                    title, { title = it }, Modifier.fillMaxWidth(), enabled = !saving, singleLine = true,
                    label = { Text(stringResource(R.string.entry_name)) },
                )
                if (saveError) Text(stringResource(R.string.progress_save_error), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(type, title) }, enabled = !saving && title.isNotBlank()) {
                Text(stringResource(R.string.entry_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.entry_cancel)) }
        },
    )
}
