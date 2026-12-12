package com.example.tripflow.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.tripflow.R
import com.example.tripflow.domain.model.NearbyPoint
import com.example.tripflow.domain.model.ReminderSettings
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.integration.location.PositionResult
import com.example.tripflow.integration.location.TripLocationProvider
import com.example.tripflow.integration.notifications.TripReminders
import com.example.tripflow.ui.info.ReminderSettingsButton
import com.example.tripflow.ui.nearby.NearbyScreen
import com.example.tripflow.ui.nearby.NearbyViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TripFlowValidationTest {
    @get:Rule val compose = createAndroidComposeRule<ValidationActivity>()

    @Test
    fun remindersAreInitiallyOffAndHaveAnAccessibleSwitchWithLargeText() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.8f)) {
                MaterialTheme { ReminderSettingsButton(FakeReminders(ReminderSettings())) }
            }
        }
        compose.onNodeWithText(label(R.string.reminder_settings)).performClick()
        compose.onNodeWithText(label(R.string.reminder_enable)).assertIsOff()
        compose.onNodeWithText(label(R.string.reminder_test)).assertDoesNotExist()
    }

    @Test
    fun blockedNotificationPermissionDisablesSendingATest() {
        compose.setContent {
            MaterialTheme { ReminderSettingsButton(FakeReminders(ReminderSettings(enabled = true))) }
        }
        compose.onNodeWithText(label(R.string.reminder_settings)).performClick()
        compose.onNodeWithText(label(R.string.reminder_blocked)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.reminder_test)).assertIsNotEnabled()
    }

    @Test
    fun permissionDeniedKeepsTheDemoPlacesAndManualSearchAvailable() {
        val viewModel = NearbyViewModel(object : TripLocationProvider {
            override suspend fun currentPosition() = PositionResult.PermissionDenied
        })
        val demo = Trip(
            "nearby-test", "Test", "FR", "Europe/Paris", emptyList(), listOf("Boulangeries"), emptyList(),
            nearbyPoints = listOf(NearbyPoint("Boulangeries", TripLocation("Boulangerie test", latitude = 49.7, longitude = 0.2))),
        )
        compose.setContent { MaterialTheme { NearbyScreen(demo, viewModel) { _, _, _ -> } } }
        compose.runOnIdle { viewModel.permissionDenied() }
        compose.onNodeWithText(label(R.string.nearby_denied)).assertIsDisplayed()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(label(R.string.nearby_origin_selector)))
        val poi = demo.nearbyPoints.first().location.name
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(poi))
        compose.onNodeWithText(poi).assertIsDisplayed()
    }

    private fun label(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private class FakeReminders(initial: ReminderSettings) : TripReminders {
        override val settings = MutableStateFlow(initial)
        override val allowed = MutableStateFlow(false)
        override suspend fun update(change: ReminderSettings.() -> ReminderSettings) {
            settings.value = settings.value.change()
        }
        override suspend fun refresh() = Unit
        override suspend fun nearby(trip: Trip, position: TripLocation) = Unit
        override suspend fun waypoint(tripId: String, pointId: String, name: String) = Unit
        override fun sendTest(): Boolean = error("Notifications are blocked during this test")
    }
}
