package com.example.tripflow

import android.os.Bundle
import android.content.Intent
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.core.view.WindowCompat
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.tripflow.data.local.ProgressDatabase
import com.example.tripflow.data.local.TripPreferences
import com.example.tripflow.data.local.RoomProgressRepository
import com.example.tripflow.data.local.RoomTripLibrary
import com.example.tripflow.integration.location.AndroidTripLocationProvider
import com.example.tripflow.domain.model.program
import com.example.tripflow.integration.notifications.AndroidTripReminders
import com.example.tripflow.integration.notifications.DayArrivalTarget
import com.example.tripflow.integration.notifications.TripReminders
import com.example.tripflow.ui.TripFlowViewModel
import com.example.tripflow.ui.TripTab
import com.example.tripflow.ui.ProgressError
import com.example.tripflow.ui.info.InformationScreen
import com.example.tripflow.ui.info.SettingsScreen
import com.example.tripflow.ui.info.TripWelcomeDialog
import com.example.tripflow.ui.nearby.NearbyScreen
import com.example.tripflow.ui.nearby.NearbyViewModel
import com.example.tripflow.ui.program.ProgramScreen
import com.example.tripflow.ui.program.hasPreciseLocation
import com.example.tripflow.ui.program.rememberRoadTracking
import com.example.tripflow.ui.rememberTripActionHandler
import com.example.tripflow.ui.theme.TripFlowTheme
import com.example.tripflow.ui.theme.TripThemeMode
import com.example.tripflow.ui.theme.TripThemeSetting
import com.example.tripflow.ui.theme.rememberTripPhoto
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var arrivalTarget by mutableStateOf<DayArrivalTarget?>(null)
    private val reminders by lazy { AndroidTripReminders(applicationContext) }
    private val nearbyViewModel: NearbyViewModel by viewModels {
        viewModelFactory {
            initializer { NearbyViewModel(AndroidTripLocationProvider(applicationContext), reminders::nearby) }
        }
    }

    private val tripViewModel: TripFlowViewModel by viewModels {
        viewModelFactory {
            initializer {
                val database = ProgressDatabase.get(applicationContext)
                TripFlowViewModel(
                    createSavedStateHandle(),
                    RoomProgressRepository(database.progressDao()),
                    RoomTripLibrary(
                        database,
                        applicationContext.filesDir.resolve("trips"),
                    ),
                    TripPreferences(applicationContext),
                    reminders::refresh,
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arrivalTarget = DayArrivalTarget.from(intent)
        enableEdgeToEdge()
        setContent {
            val appearance = remember { getSharedPreferences("appearance", MODE_PRIVATE) }
            var themeMode by remember {
                val previous = appearance.getString("theme_mode", null)
                val initial = TripThemeMode.entries.firstOrNull { it.name == previous }
                    ?: if (appearance.contains("dark_theme")) {
                        if (appearance.getBoolean("dark_theme", false)) TripThemeMode.DARK else TripThemeMode.LIGHT
                    } else TripThemeMode.SYSTEM
                mutableStateOf(initial)
            }
            val darkTheme = when (themeMode) {
                TripThemeMode.LIGHT -> false
                TripThemeMode.DARK -> true
                TripThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            TripFlowTheme(darkTheme = darkTheme) {
                TripFlowApp(
                    tripViewModel, nearbyViewModel, reminders, themeMode, onExit = ::finish,
                    arrivalTarget = arrivalTarget,
                    onArrivalDismiss = {
                        arrivalTarget = null
                        if (DayArrivalTarget.from(intent) != null) intent.data = null
                    },
                ) { option ->
                    themeMode = option
                    appearance.edit().putString("theme_mode", option.name).apply()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        arrivalTarget = DayArrivalTarget.from(intent)
    }
    override fun onResume() {
        super.onResume()
        tripViewModel.openTodayAfterDateChange()
        lifecycleScope.launch { reminders.refresh() }
    }

    override fun onStop() {
        nearbyViewModel.cancelRequest()
        super.onStop()
    }
}

@Composable
private fun TripFlowApp(
    viewModel: TripFlowViewModel,
    nearbyViewModel: NearbyViewModel,
    reminders: TripReminders,
    themeMode: TripThemeMode,
    onExit: () -> Unit,
    arrivalTarget: DayArrivalTarget?,
    onArrivalDismiss: () -> Unit,
    onThemeChange: (TripThemeMode) -> Unit,
) {
    val tabName by viewModel.selectedTab.collectAsState()
    val library by viewModel.library.collectAsState()
    val welcomeTripId by viewModel.welcomeTripId.collectAsState()
    val tabStates = rememberSaveableStateHolder()
    val program by viewModel.program.collectAsState()
    val hasTrip = library.activeId != null && library.activeId == program.trip.id
    val selectedTab = if (hasTrip) TripTab.entries.firstOrNull { it.name == tabName } ?: TripTab.PROGRAM
        else TripTab.SETTINGS
    val cover = rememberTripPhoto(program.trip.id, program.trip.coverImage, viewModel::findTripFile)
    val onTripAction = rememberTripActionHandler(viewModel)
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var locationAllowed by remember(context) { mutableStateOf(context.hasPreciseLocation()) }
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) locationAllowed = context.hasPreciseLocation()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val reminderSettings by reminders.settings.collectAsState()
    val trackingDay = program.openDay ?: program.day
    val trackingEntries = remember(trackingDay, program.progress) {
        trackingDay?.program(program.progress[trackingDay.id].orEmpty()).orEmpty()
    }
    val trackingPreferences = remember(context) { context.getSharedPreferences("road_tracking", android.content.Context.MODE_PRIVATE) }
    val tripId = program.trip.id
    val legacyAutomaticTracking = remember(trackingPreferences) {
        trackingPreferences.getBoolean("automatic", true)
    }
    var trackingOverrides by remember(tripId) { mutableStateOf(emptyMap<String, Boolean>()) }
    fun trackingKey(dayId: String) = "${tripId.length}:$tripId$dayId"
    fun automaticForDay(dayId: String?): Boolean = dayId?.let {
        trackingOverrides[it] ?: trackingPreferences.getBoolean(trackingKey(it), legacyAutomaticTracking)
    } ?: false
    val automaticTracking = automaticForDay(program.day?.id)
    val trackingEnabled = automaticForDay(trackingDay?.id)
    var manualTrackingRequest by remember { mutableStateOf(0) }
    val tracking = rememberRoadTracking(
        tripId, trackingEntries, trackingEnabled && locationAllowed && program.activeDay != null &&
            hasTrip && !program.loading && !library.busy,
        program.trip.roadMode, program.trip.type, reminderSettings, viewModel::findTripFile, reminders::waypoint,
        recordVisits = { ids -> program.activeDay?.let { viewModel.recordVisits(program.trip.id, it.id, ids) } },
        finishRoute = { id ->
            program.activeDay?.let {
                viewModel.finishTrackedRoute(program.trip.id, it.id, id)
            }
        },
        manualRequest = manualTrackingRequest,
        followDay = program.activeDay != null,
    )

    var firstBackAt by remember(selectedTab) { mutableStateOf<Long?>(null) }
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = !confirmExit) {
        if (hasTrip && selectedTab != TripTab.PROGRAM) {
            viewModel.selectTab(TripTab.PROGRAM)
        } else {
            val now = SystemClock.elapsedRealtime()
            if (firstBackAt?.let { now - it <= 2_000L } == true) {
                confirmExit = true
                firstBackAt = null
            } else {
                firstBackAt = now
                Toast.makeText(context, R.string.back_press_again, Toast.LENGTH_SHORT).show()
            }
        }
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text(stringResource(R.string.exit_tripflow_title)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmExit = false
                    onExit()
                }) { Text(stringResource(R.string.exit_tripflow_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false }) { Text(stringResource(R.string.entry_cancel)) }
            },
        )
    }

    val arrivalDay = program.activeDay?.takeIf {
        arrivalTarget?.tripId == program.trip.id && arrivalTarget.dayId == it.id
    }
    LaunchedEffect(arrivalTarget, arrivalDay?.id, program.loading, library.busy) {
        if (arrivalTarget != null && !program.loading && !library.busy) {
            if (arrivalDay == null) onArrivalDismiss()
            else {
                viewModel.selectTab(TripTab.PROGRAM)
                viewModel.selectDay(arrivalDay)
            }
        }
    }
    if (arrivalDay != null && arrivalTarget != null && !program.loading && !library.busy) {
        AlertDialog(
            onDismissRequest = onArrivalDismiss,
            title = { Text(stringResource(R.string.reminder_day_arrival_title)) },
            text = { Text(stringResource(R.string.reminder_day_arrival_confirm, arrivalDay.title)) },
            confirmButton = {
                TextButton(enabled = !program.saving && program.error != ProgressError.LOAD, onClick = {
                    viewModel.finishDayFromReminder(arrivalTarget.tripId, arrivalTarget.dayId)
                    onArrivalDismiss()
                }) { Text(stringResource(R.string.program_finish_day)) }
            },
            dismissButton = {
                TextButton(onClick = onArrivalDismiss) { Text(stringResource(R.string.reminder_day_arrival_continue)) }
            },
        )
    }
    if (hasTrip && !library.busy && welcomeTripId == program.trip.id) {
        program.trip.welcomeMessage?.let { message ->
            TripWelcomeDialog(program.trip.name, message) { viewModel.openWelcomedTrip(program.trip.id) }
        }
    }

    Scaffold(
        bottomBar = {
            val colors = MaterialTheme.colorScheme
            val barColor = colors.surfaceContainer
            val iconColor = colors.onSurfaceVariant
            val itemColors = NavigationBarItemDefaults.colors(
                selectedIconColor = barColor,
                unselectedIconColor = iconColor,
                indicatorColor = iconColor,
            )
            val lockedColors = NavigationBarItemDefaults.colors(
                unselectedIconColor = colors.onSurface.copy(alpha = 0.38f),
                unselectedTextColor = colors.onSurface.copy(alpha = 0.38f),
            )
            NavigationBar(containerColor = barColor) {
                TripTab.entries.forEach { tab ->
                    val (label, icon) = when (tab) {
                        TripTab.PROGRAM -> R.string.tab_program to R.drawable.ic_tab_program
                        TripTab.NEARBY -> R.string.tab_nearby to R.drawable.ic_tab_nearby
                        TripTab.INFORMATION -> R.string.tab_information to R.drawable.ic_tab_information
                        TripTab.SETTINGS -> R.string.tab_settings to R.drawable.ic_tab_settings
                    }
                    val locked = !hasTrip && tab != TripTab.SETTINGS
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        colors = if (locked) lockedColors else itemColors,
                        onClick = {
                            if (locked) {
                                if (!library.busy) Toast.makeText(context, R.string.import_trip_first, Toast.LENGTH_SHORT).show()
                            } else viewModel.selectTab(tab)
                        },
                        icon = { Icon(painterResource(icon), contentDescription = null) },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            tabStates.SaveableStateProvider(selectedTab.name) {
                when (selectedTab) {
                    TripTab.PROGRAM -> ProgramScreen(
                        viewModel, cover, onTripAction, locationAllowed,
                        { locationAllowed = context.hasPreciseLocation() },
                        tracking.takeIf { trackingDay?.id == program.day?.id }, reminderSettings,
                        automaticTracking = automaticTracking,
                        onAutomaticTrackingChange = { enabled ->
                            program.day?.id?.let { dayId ->
                                trackingPreferences.edit().putBoolean(trackingKey(dayId), enabled).apply()
                                trackingOverrides = trackingOverrides + (dayId to enabled)
                            }
                        },
                        onManualTracking = {
                            if (program.activeDay?.id == program.day?.id && !trackingEnabled) manualTrackingRequest++
                        },
                    )
                    TripTab.NEARBY -> NearbyScreen(
                        trip = program.trip,
                        viewModel = nearbyViewModel,
                        cover = cover,
                        dayPlaces = (program.activeDay ?: program.day)?.let { day ->
                            day.program(program.progress[day.id].orEmpty()).mapNotNull { it.activity.location }
                        }.orEmpty(),
                        onTripAction = onTripAction,
                    )
                    TripTab.INFORMATION -> InformationScreen(program, cover, viewModel::findTripFile, onTripAction)
                    TripTab.SETTINGS -> SettingsScreen(
                        viewModel = viewModel,
                        trip = program.trip,
                        cover = cover,
                        progressBusy = program.saving || program.loading,
                        reminders = reminders,
                        resetError = program.error == ProgressError.SAVE,
                        appearanceSettings = { TripThemeSetting(themeMode, onThemeChange) },
                    )
                }
            }
        }
    }
}
