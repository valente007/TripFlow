package com.example.tripflow.ui.nearby

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.tripflow.R
import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripAction
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.domain.model.nearbyResults
import com.example.tripflow.integration.location.PositionResult
import com.example.tripflow.ui.theme.TripHero
import com.example.tripflow.ui.theme.rememberTripPhoto
import com.example.tripflow.ui.theme.TripSpacing
import com.example.tripflow.ui.theme.TripOutlinedCard
import java.io.File
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun NearbyScreen(
    trip: Trip,
    viewModel: NearbyViewModel,
    findFile: suspend (String, String) -> File? = { _, _ -> null },
    onTripAction: (String, TripAction, TripLocation?) -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()
    var category by remember(trip.id) { mutableStateOf<String?>(null) }
    var selectedPlace by remember(trip.id) { mutableStateOf<TripLocation?>(null) }
    var manualPlace by remember(trip.id) { mutableStateOf("") }
    var choosingPlace by remember { mutableStateOf(false) }
    val places = remember(trip) { trip.days.flatMap { it.activities }.mapNotNull { it.location }.distinct() }
    val categories = remember(trip) {
        (trip.nearbyServices + trip.nearbyPoints.map { it.category }).distinctBy { it.lowercase() }
    }
    val position = (state.position as? PositionResult.Found)?.location
    val origin = position ?: selectedPlace
    val searchOrigin = origin ?: manualPlace.trim().takeIf(String::isNotEmpty)?.let { TripLocation(name = it) }
    val results = remember(trip, category, origin) { trip.nearbyResults(category, origin) }

    DisposableEffect(trip.id, viewModel) {
        onDispose { viewModel.clearPosition() }
    }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it }) viewModel.locate(trip) else viewModel.permissionDenied()
    }
    val status = when {
        state.locating -> R.string.nearby_locating
        else -> when (state.position) {
            is PositionResult.Found -> R.string.nearby_located
            PositionResult.PermissionDenied -> R.string.nearby_denied
            PositionResult.Disabled -> R.string.nearby_disabled
            PositionResult.Unavailable -> R.string.nearby_no_fix
            null -> null
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = TripSpacing.screen, end = TripSpacing.screen, bottom = TripSpacing.screen,
        ),
        verticalArrangement = Arrangement.spacedBy(TripSpacing.medium),
    ) {
        item {
            TripHero(stringResource(R.string.tab_nearby), rememberTripPhoto(trip.id, trip.coverImage, findFile), trip.coverImage != null)
        }
        item {
            TripOutlinedCard(
                Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                emphasized = true,
            ) {
                Column(Modifier.padding(TripSpacing.card), verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(TripSpacing.medium),
                    ) {
                        NearbyIcon(if (position != null) R.drawable.ic_nearby_gps else R.drawable.ic_tab_nearby)
                        Column(Modifier.weight(1f)) {
                            val title = if (position != null) R.string.nearby_current_position else R.string.nearby_reference
                            Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                            selectedPlace?.let { Text(it.name) }
                            if (status != null) {
                                Text(
                                    stringResource(status),
                                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                        Button(enabled = !state.locating, onClick = {
                            selectedPlace = null
                            manualPlace = ""
                            val locationPermissions = arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            )
                            if (locationPermissions.any {
                                    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                                }) {
                                viewModel.locate(trip)
                            } else {
                                permissions.launch(locationPermissions)
                            }
                        }) {
                            Text(stringResource(if (position != null) R.string.nearby_refresh_position else R.string.nearby_use_location))
                        }
                        if (places.isNotEmpty()) {
                            Box {
                                TextButton(onClick = { choosingPlace = true }) {
                                    Text(stringResource(R.string.nearby_choose_place))
                                }
                                DropdownMenu(expanded = choosingPlace, onDismissRequest = { choosingPlace = false }) {
                                    places.forEach { place ->
                                        DropdownMenuItem(text = { Text(place.name) }, onClick = {
                                            choosingPlace = false
                                            manualPlace = ""
                                            viewModel.clearPosition()
                                            selectedPlace = place
                                        })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = manualPlace,
                onValueChange = {
                    selectedPlace = null
                    viewModel.clearPosition()
                    manualPlace = it
                },
                label = { Text(stringResource(R.string.nearby_enter_place)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_nearby_search), contentDescription = null) },
                shape = MaterialTheme.shapes.large,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (categories.isNotEmpty()) item {
            Text(stringResource(R.string.trip_categories), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                CategoryChip(stringResource(R.string.nearby_all_categories), R.drawable.ic_nearby_all, category == null) {
                    category = null
                }
                categories.forEach { option ->
                    CategoryChip(option, categoryIcon(option), category == option) {
                        category = if (category == option) null else option
                    }
                }
            }
            category?.let { query ->
                if (position != null) Text(stringResource(R.string.nearby_location_shared), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = {
                    onTripAction(trip.id, TripAction(ActionType.NEARBY_SEARCH, query, category = query), searchOrigin)
                }) { Text(stringResource(R.string.nearby_external_search)) }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    pluralStringResource(R.plurals.nearby_result_count, results.size, results.size),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(stringResource(R.string.nearby_trip_places), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (results.isEmpty()) item {
            TripOutlinedCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.nearby_no_trip_places), Modifier.padding(TripSpacing.card))
            }
        }
        items(results) { result ->
            val location = result.point.location
            TripOutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(TripSpacing.card), verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(TripSpacing.medium)) {
                        NearbyIcon(categoryIcon(result.point.category))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(location.name, style = MaterialTheme.typography.titleMedium)
                            Text(result.point.category, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            location.address?.let { Text(it) }
                            result.distanceMeters?.let { distance ->
                                Text(
                                    if (distance < 1_000) stringResource(R.string.nearby_meters, distance.roundToInt())
                                    else stringResource(R.string.nearby_kilometers, distance / 1_000),
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                    val mapLabel = stringResource(R.string.nearby_open_place_map, location.name)
                    TextButton(modifier = Modifier.semantics { contentDescription = mapLabel }, onClick = {
                        onTripAction(trip.id, TripAction(ActionType.NAVIGATION, location.name), location)
                    }) { Text(stringResource(R.string.nearby_open_map)) }
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(label: String, icon: Int, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.heightIn(min = TripSpacing.touchTarget),
        label = { Text(label) },
        leadingIcon = { Icon(painterResource(icon), null, Modifier.size(FilterChipDefaults.IconSize)) },
    )
}

@Composable
private fun NearbyIcon(icon: Int) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(44.dp).background(colors.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = colors.onSecondaryContainer)
    }
}

private val categoryAccents = Regex("\\p{M}+")

private fun categoryIcon(category: String): Int {
    val label = Normalizer.normalize(category.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(categoryAccents, "")
    return when {
        "boulanger" in label || "bakery" in label -> R.drawable.ic_nearby_bakery
        "restaurant" in label || "cafe" in label -> R.drawable.ic_nearby_food
        "reparation" in label || "repair" in label -> R.drawable.ic_nearby_services
        "velo" in label || "bike" in label -> R.drawable.ic_activity_bike
        "point de vue" in label || "viewpoint" in label -> R.drawable.ic_activity_visit
        "hebergement" in label || "hotel" in label -> R.drawable.ic_nearby_stay
        "taxi" in label || "transport" in label || "parking" in label -> R.drawable.ic_activity_ride
        else -> R.drawable.ic_tab_nearby
    }
}
