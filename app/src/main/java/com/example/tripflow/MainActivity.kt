package com.example.tripflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.tripflow.data.local.DemoTripRepository
import com.example.tripflow.data.local.ProgressDatabase
import com.example.tripflow.data.local.RoomProgressRepository
import com.example.tripflow.ui.TripFlowViewModel
import com.example.tripflow.ui.TripTab
import com.example.tripflow.ui.info.InformationScreen
import com.example.tripflow.ui.nearby.NearbyScreen
import com.example.tripflow.ui.program.ProgramScreen
import com.example.tripflow.ui.theme.TripFlowTheme

class MainActivity : ComponentActivity() {
    private val tripViewModel: TripFlowViewModel by viewModels {
        viewModelFactory {
            initializer {
                TripFlowViewModel(
                    DemoTripRepository,
                    createSavedStateHandle(),
                    RoomProgressRepository(ProgressDatabase.get(applicationContext).progressDao()),
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TripFlowTheme {
                TripFlowApp(tripViewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TripFlowApp(viewModel: TripFlowViewModel) {
    val tabName by viewModel.selectedTab.collectAsState()
    val selectedTab = TripTab.entries.firstOrNull { it.name == tabName } ?: TripTab.PROGRAM
    val tabStates = rememberSaveableStateHolder()

    Scaffold { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = selectedTab.ordinal) {
                TripTab.entries.forEach { tab ->
                    val label = when (tab) {
                        TripTab.PROGRAM -> R.string.tab_program
                        TripTab.NEARBY -> R.string.tab_nearby
                        TripTab.INFORMATION -> R.string.tab_information
                    }
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        text = {
                            Text(
                                text = stringResource(label),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                            )
                        },
                    )
                }
            }

            tabStates.SaveableStateProvider(selectedTab.name) {
                when (selectedTab) {
                    TripTab.PROGRAM -> ProgramScreen(viewModel)
                    TripTab.NEARBY -> NearbyScreen(viewModel.trip.nearbyServices)
                    TripTab.INFORMATION -> InformationScreen(viewModel.trip.information)
                }
            }
        }
    }
}
