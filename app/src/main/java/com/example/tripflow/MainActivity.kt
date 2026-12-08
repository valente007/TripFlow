package com.example.tripflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.NavigationBarItem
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
import com.example.tripflow.ui.info.InformationScreen
import com.example.tripflow.ui.nearby.NearbyScreen
import com.example.tripflow.ui.nearby.NearbyViewModel
import com.example.tripflow.ui.program.ProgramScreen
import com.example.tripflow.ui.rememberTripActionHandler
import com.example.tripflow.ui.theme.TripFlowTheme
import com.example.tripflow.ui.theme.TripThemeSetting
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
            var darkTheme by remember { mutableStateOf(appearance.getBoolean("dark_theme", false)) }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            TripFlowTheme(darkTheme = darkTheme) {
                TripFlowApp(tripViewModel, nearbyViewModel, reminders, darkTheme) { enabled ->
                    darkTheme = enabled
                    appearance.edit().putBoolean("dark_theme", enabled).apply()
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
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
) {
    val tabName by viewModel.selectedTab.collectAsState()
    val selectedTab = TripTab.entries.firstOrNull { it.name == tabName } ?: TripTab.PROGRAM
    val tabStates = rememberSaveableStateHolder()
    val program by viewModel.program.collectAsState()
    val onTripAction = rememberTripActionHandler(viewModel)

    Scaffold(
        bottomBar = {
            NavigationBar {
                TripTab.entries.forEach { tab ->
                    val (label, icon) = when (tab) {
                        TripTab.PROGRAM -> R.string.tab_program to R.drawable.ic_tab_program
                        TripTab.NEARBY -> R.string.tab_nearby to R.drawable.ic_tab_nearby
                        TripTab.INFORMATION -> R.string.tab_information to R.drawable.ic_tab_information
                    }
                    NavigationBarItem(
                        selected = selectedTab == tab,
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
                    TripTab.PROGRAM -> ProgramScreen(viewModel, onTripAction, reminders::waypoint)
                    TripTab.NEARBY -> NearbyScreen(
                        program.trip, nearbyViewModel, viewModel::findTripFile, onTripAction,
                    )
                    TripTab.INFORMATION -> InformationScreen(
                        viewModel,
                        program.trip,
                        program.saving || program.loading,
                        reminders,
                        onTripAction,
                        appearanceSettings = {
                            TripThemeSetting(darkTheme, onDarkThemeChange)
                        },
                    )
                }
            }
        }
    }
}
