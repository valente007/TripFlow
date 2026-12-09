package com.example.tripflow

import android.os.Bundle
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
import com.example.tripflow.data.local.DemoTripRepository
import com.example.tripflow.data.local.ProgressDatabase
import com.example.tripflow.data.local.RoomProgressRepository
import com.example.tripflow.data.local.RoomTripLibrary
import com.example.tripflow.integration.location.AndroidTripLocationProvider
import com.example.tripflow.integration.notifications.AndroidTripReminders
import com.example.tripflow.integration.notifications.TripReminders
import com.example.tripflow.ui.TripFlowViewModel
import com.example.tripflow.ui.TripTab
import com.example.tripflow.ui.ProgressError
import com.example.tripflow.ui.info.InformationScreen
import com.example.tripflow.ui.info.SettingsScreen
import com.example.tripflow.ui.nearby.NearbyScreen
import com.example.tripflow.ui.nearby.NearbyViewModel
import com.example.tripflow.ui.program.ProgramScreen
import com.example.tripflow.ui.rememberTripActionHandler
import com.example.tripflow.ui.theme.TripFlowTheme
import com.example.tripflow.ui.theme.TripThemeMode
import com.example.tripflow.ui.theme.TripThemeSetting
import com.example.tripflow.ui.theme.rememberTripPhoto
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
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
                    DemoTripRepository,
                    createSavedStateHandle(),
                    RoomProgressRepository(database.progressDao()),
                    RoomTripLibrary(
                        database,
                        applicationContext.filesDir.resolve("trips"),
                        DemoTripRepository.getActiveTrip().id,
                    ),
                    reminders::refresh,
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                TripFlowApp(tripViewModel, nearbyViewModel, reminders, themeMode) { option ->
                    themeMode = option
                    appearance.edit().putString("theme_mode", option.name).apply()
                }
            }
        }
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
    onThemeChange: (TripThemeMode) -> Unit,
) {
    val tabName by viewModel.selectedTab.collectAsState()
    val selectedTab = TripTab.entries.firstOrNull { it.name == tabName } ?: TripTab.PROGRAM
    val tabStates = rememberSaveableStateHolder()
    val program by viewModel.program.collectAsState()
    val cover = rememberTripPhoto(program.trip.id, program.trip.coverImage, viewModel::findTripFile)
    val onTripAction = rememberTripActionHandler(viewModel)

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
            NavigationBar(containerColor = barColor) {
                TripTab.entries.forEach { tab ->
                    val (label, icon) = when (tab) {
                        TripTab.PROGRAM -> R.string.tab_program to R.drawable.ic_tab_program
                        TripTab.NEARBY -> R.string.tab_nearby to R.drawable.ic_tab_nearby
                        TripTab.INFORMATION -> R.string.tab_information to R.drawable.ic_tab_information
                        TripTab.SETTINGS -> R.string.tab_settings to R.drawable.ic_tab_settings
                    }
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        colors = itemColors,
                        onClick = { viewModel.selectTab(tab) },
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
                    TripTab.PROGRAM -> ProgramScreen(viewModel, cover, onTripAction, reminders::waypoint)
                    TripTab.NEARBY -> NearbyScreen(
                        program.trip, nearbyViewModel, cover, onTripAction,
                    )
                    TripTab.INFORMATION -> InformationScreen(program, cover, onTripAction)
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
