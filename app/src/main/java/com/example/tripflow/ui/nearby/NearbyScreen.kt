package com.example.tripflow.ui.nearby

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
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
import com.example.tripflow.domain.model.DEFAULT_NEARBY_RADIUS_METERS
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripAction
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.domain.model.nearbyResults
import com.example.tripflow.integration.location.PositionResult
import com.example.tripflow.integration.location.AndroidTripGeocoder
import com.example.tripflow.integration.places.GoogleNearbyPlaceSearch
import com.example.tripflow.integration.places.GooglePlaceDetailsActivity
import com.example.tripflow.integration.places.googleMapsKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.example.tripflow.ui.theme.TripHero
import com.example.tripflow.ui.theme.TripSpacing
import com.example.tripflow.ui.theme.TripOutlinedCard
import java.text.Collator
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

private enum class NearbyOrigin(val label: Int) {
    POSITION(R.string.nearby_origin_position),
    DAY_PLACE(R.string.nearby_origin_day),
    ADDRESS(R.string.nearby_origin_address),
}

@Composable
internal fun NearbyScreen(
    trip: Trip,
    viewModel: NearbyViewModel,
    cover: ImageBitmap? = null,
    dayPlaces: List<TripLocation> = emptyList(),
    onTripAction: (String, TripAction, TripLocation?) -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()
    val nearbyPreferences = remember(context) { context.getSharedPreferences("nearby_search", Context.MODE_PRIVATE) }
    var radiusMeters by remember(nearbyPreferences) {
        mutableStateOf(nearbyPreferences.getInt("radius_meters", DEFAULT_NEARBY_RADIUS_METERS))
    }
    var choosingRadius by remember { mutableStateOf(false) }
    val geocoder = remember(context) { AndroidTripGeocoder(context.applicationContext) }
    var category by rememberSaveable(trip.id) { mutableStateOf<String?>(null) }
    var originMode by rememberSaveable(trip.id) { mutableStateOf(NearbyOrigin.POSITION) }
    var searchMode by rememberSaveable(trip.id) { mutableStateOf(false) }
    var selectedPlace by remember(trip.id, dayPlaces) { mutableStateOf<TripLocation?>(null) }
    var manualPlace by rememberSaveable(trip.id) { mutableStateOf("") }
    var submittedAddress by rememberSaveable(trip.id) { mutableStateOf<String?>(null) }
    var choosingPlace by remember { mutableStateOf(false) }
    var choosingOrigin by remember { mutableStateOf(false) }
    var choosingCategory by remember { mutableStateOf(false) }
    val places = remember(dayPlaces) { dayPlaces.distinct() }
    val categories = remember(trip) {
        (trip.nearbyServices + trip.nearbyPoints.map { it.category }).distinctBy { it.lowercase(Locale.ROOT) }
            .sortedWith(Collator.getInstance(Locale.FRENCH))
    }
    val position = (state.position as? PositionResult.Found)?.location
    var positionAddress by remember(position) { mutableStateOf<String?>(null) }
    LaunchedEffect(position) {
        positionAddress = position?.let { geocoder.addressOf(it) }
    }
    val unresolvedOrigin = when (originMode) {
        NearbyOrigin.POSITION -> position
        NearbyOrigin.DAY_PLACE -> selectedPlace
        NearbyOrigin.ADDRESS -> submittedAddress?.let { TripLocation(it, address = it) }
    }
    var resolvedOrigin by remember(unresolvedOrigin) { mutableStateOf<TripLocation?>(null) }
    var resolving by remember(unresolvedOrigin) { mutableStateOf(unresolvedOrigin?.let { it.latitude == null } == true) }
    LaunchedEffect(unresolvedOrigin) {
        if (unresolvedOrigin != null && unresolvedOrigin.latitude == null) {
            resolvedOrigin = geocoder.locate(unresolvedOrigin.address ?: unresolvedOrigin.name)
            resolving = false
        }
    }
    val origin = resolvedOrigin ?: unresolvedOrigin
    val results = remember(trip, category, origin, radiusMeters) { trip.nearbyResults(category, origin, radiusMeters) }
    val mapsKey = remember(context) { context.googleMapsKey() }
    val scope = rememberCoroutineScope()
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var searching by remember(origin, category, searchMode, radiusMeters) { mutableStateOf(false) }
    var searched by remember(origin, category, searchMode, radiusMeters) { mutableStateOf(false) }
    var searchFailed by remember(origin, category, searchMode, radiusMeters) { mutableStateOf(false) }
    var foundPins by remember(origin, category, searchMode, radiusMeters) { mutableStateOf<List<NearbyMapPin>>(emptyList()) }
    var selectedPin by remember { mutableStateOf<NearbyMapPin?>(null) }
    LaunchedEffect(origin, category, searchMode, radiusMeters) { searchJob?.cancel() }
    val mapReady = mapsKey != null && origin?.latitude != null && origin.longitude != null
    val pins = if (searchMode) foundPins else remember(results) { results.map { NearbyMapPin(it.point.location) } }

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

    val locate = {
        val requested = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (requested.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }) {
            viewModel.locate(trip)
        } else {
            permissions.launch(requested)
        }
    }

    LaunchedEffect(trip.id, viewModel) {
        val hasLocationPermission = listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ).any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        if (hasLocationPermission && position == null && !state.locating) viewModel.locate(trip)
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
            TripHero(stringResource(R.string.tab_nearby), cover, trip.coverImage != null, listState)
        }
        item(key = "nearby-street-map") {
            NearbyStreetMap(position, state.locating, locate)
        }
        item {
            TripOutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(TripSpacing.card), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box {
                        NearbySelector(
                            stringResource(R.string.nearby_origin_selector),
                            stringResource(originMode.label),
                            onClick = { choosingOrigin = true },
                        )
                        DropdownMenu(expanded = choosingOrigin, onDismissRequest = { choosingOrigin = false }) {
                            NearbyOrigin.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(mode.label)) },
                                    trailingIcon = { NearbySelectedCheck(originMode == mode) },
                                    onClick = {
                                        originMode = mode
                                        choosingOrigin = false
                                        if (mode == NearbyOrigin.POSITION && position == null && !state.locating) locate()
                                    },
                                )
                            }
                        }
                    }
                    val addressLabel = stringResource(R.string.nearby_address_label)
                    when (originMode) {
                        NearbyOrigin.POSITION -> {
                            if (position != null) {
                                Text(
                                    positionAddress ?: stringResource(
                                        R.string.nearby_coordinates, position.latitude ?: 0.0, position.longitude ?: 0.0,
                                    ),
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                if (status != null) Text(
                                    stringResource(status),
                                    Modifier.padding(horizontal = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (!state.locating) {
                                    TextButton(onClick = locate) { Text(stringResource(R.string.nearby_use_location)) }
                                }
                            }
                        }
                        NearbyOrigin.DAY_PLACE -> if (places.isEmpty()) {
                            Text(stringResource(R.string.nearby_no_day_places), Modifier.padding(horizontal = 8.dp))
                        } else Box {
                            NearbySelector(
                                stringResource(R.string.nearby_day_place_selector),
                                selectedPlace?.name ?: stringResource(R.string.nearby_choose_day_place),
                                onClick = { choosingPlace = true },
                            )
                            DropdownMenu(expanded = choosingPlace, onDismissRequest = { choosingPlace = false }) {
                                places.forEach { place ->
                                    DropdownMenuItem(
                                        text = { Text(place.name) },
                                        trailingIcon = { NearbySelectedCheck(selectedPlace == place) },
                                        onClick = {
                                            selectedPlace = place
                                            choosingPlace = false
                                        },
                                    )
                                }
                            }
                        }
                        NearbyOrigin.ADDRESS -> {
                            OutlinedTextField(
                                value = manualPlace,
                                onValueChange = { manualPlace = it; submittedAddress = null },
                                label = { Text(addressLabel) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            TextButton(
                                onClick = { submittedAddress = manualPlace.trim() },
                                enabled = manualPlace.isNotBlank() && !resolving,
                            ) { Text(stringResource(R.string.nearby_use_address)) }
                        }
                    }
                    if (resolving) Text(stringResource(R.string.nearby_resolving_address))
                    if (!resolving && origin != null && origin.latitude == null) {
                        Text(stringResource(R.string.nearby_address_no_coordinates))
                    }
                }
            }
        }
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(R.string.nearby_saved, R.string.nearby_search_tab).forEachIndexed { index, label ->
                    val search = index == 1
                    SegmentedButton(
                        selected = searchMode == search,
                        onClick = { searchMode = search },
                        shape = SegmentedButtonDefaults.itemShape(index, 2),
                        icon = {},
                    ) { Text(stringResource(label)) }
                }
            }
        }
        if (categories.isNotEmpty()) item {
            NearbySelector(
                stringResource(R.string.nearby_category_selector),
                category ?: stringResource(R.string.nearby_all_categories),
                icon = category?.let(::categoryIcon) ?: R.drawable.ic_nearby_all,
                onClick = { choosingCategory = true },
            )
        }
        item {
            Box {
                NearbySelector(
                    stringResource(R.string.nearby_radius_selector),
                    stringResource(R.string.nearby_radius_km, radiusMeters / 1_000),
                    onClick = { choosingRadius = true },
                )
                DropdownMenu(expanded = choosingRadius, onDismissRequest = { choosingRadius = false }) {
                    listOf(1, 2, 5, 10, 20).forEach { km ->
                        val meters = km * 1_000
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.nearby_radius_km, km)) },
                            trailingIcon = { NearbySelectedCheck(radiusMeters == meters) },
                            onClick = {
                                radiusMeters = meters
                                nearbyPreferences.edit().putInt("radius_meters", meters).apply()
                                choosingRadius = false
                            },
                        )
                    }
                }
            }
        }
        if (searchMode) item {
            val query = category ?: stringResource(R.string.nearby_generic_query)
            if (mapsKey != null) {
                Column(verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                    Button(
                        enabled = mapReady && !searching,
                        onClick = {
                            val center = origin ?: return@Button
                            searching = true
                            searched = false
                            searchFailed = false
                            foundPins = emptyList()
                            searchJob = scope.launch {
                                try {
                                    foundPins = GoogleNearbyPlaceSearch(context, mapsKey).search(center, category, radiusMeters).map {
                                        NearbyMapPin(it.location, googleId = it.id)
                                    }
                                    searched = true
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    searchFailed = true
                                } finally {
                                    searching = false
                                }
                            }
                        },
                    ) { Text(stringResource(R.string.nearby_google_search)) }
                    when {
                        searching -> Text(stringResource(R.string.nearby_google_searching))
                        searchFailed -> Text(stringResource(R.string.nearby_google_search_failed))
                        searched && foundPins.isEmpty() -> Text(stringResource(R.string.nearby_google_no_results))
                    }
                }
            }
            FilledTonalButton(
                onClick = { onTripAction(trip.id, TripAction(ActionType.NEARBY_SEARCH, query, category = query), origin) },
                modifier = Modifier.fillMaxWidth().heightIn(min = TripSpacing.touchTarget),
                enabled = origin != null,
            ) { Text(stringResource(R.string.nearby_external_search)) }
        }
        if (mapReady) item {
            NearbyGoogleMap(origin, pins) { pin ->
                if (pin.googleId != null) GooglePlaceDetailsActivity.open(context, pin.googleId)
                else selectedPin = pin
            }
        } else if (mapsKey != null) item {
            Text(stringResource(R.string.nearby_map_choose_origin))
        }
        if (!searchMode) item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    pluralStringResource(R.plurals.nearby_result_count, results.size, results.size),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(stringResource(R.string.nearby_trip_places), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!searchMode && results.isEmpty()) item {
            TripOutlinedCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.nearby_no_trip_places), Modifier.padding(TripSpacing.card))
            }
        }
        items(if (searchMode) emptyList() else results) { result ->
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
    if (choosingCategory) {
        NearbyCategorySheet(categories, category, onClose = { choosingCategory = false }) {
            category = it
            choosingCategory = false
        }
    }
    selectedPin?.let { pin ->
        val location = pin.location
        AlertDialog(
            onDismissRequest = { selectedPin = null },
            title = { Text(location.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                    val result = results.firstOrNull { it.point.location == location }
                    result?.let { Text(it.point.category) }
                    location.address?.let { Text(it) }
                    TextButton(onClick = {
                        onTripAction(trip.id, TripAction(ActionType.NAVIGATION, location.name), location)
                    }) { Text(stringResource(R.string.nearby_open_map)) }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedPin = null }) { Text(stringResource(R.string.trip_action_close)) }
            },
        )
    }
}

@Composable
private fun NearbySelector(label: String, value: String, icon: Int? = null, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = TripSpacing.touchTarget),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            icon?.let { Icon(painterResource(it), null, Modifier.size(18.dp)) }
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Icon(painterResource(R.drawable.ic_nearby_dropdown), null, Modifier.size(18.dp))
        }
    }
}

@Composable
private fun NearbySelectedCheck(selected: Boolean) {
    if (selected) Icon(
        painterResource(R.drawable.ic_info_check),
        stringResource(R.string.nearby_option_selected),
        Modifier.size(20.dp),
        tint = MaterialTheme.colorScheme.primary,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NearbyCategorySheet(
    categories: List<String>,
    selected: String?,
    onClose: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onClose) {
        LazyColumn(contentPadding = PaddingValues(horizontal = TripSpacing.medium, vertical = TripSpacing.small)) {
            item {
                Text(
                    stringResource(R.string.trip_categories),
                    Modifier.padding(TripSpacing.small).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            items(listOf<String?>(null) + categories) { category ->
                DropdownMenuItem(
                    text = { Text(category ?: stringResource(R.string.nearby_all_categories)) },
                    leadingIcon = {
                        Icon(painterResource(category?.let(::categoryIcon) ?: R.drawable.ic_nearby_all), null, Modifier.size(20.dp))
                    },
                    trailingIcon = { NearbySelectedCheck(selected == category) },
                    onClick = { onSelect(category) },
                )
            }
        }
    }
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
