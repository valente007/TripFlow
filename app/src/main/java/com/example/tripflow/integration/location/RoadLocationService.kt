package com.example.tripflow.integration.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.tripflow.MainActivity
import com.example.tripflow.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal const val ROAD_FIX_INTERVAL = 12_000L

internal class RoadLocationService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sampler: Job? = null

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            startForeground(NOTIFICATION_ID, trackingNotification())
        } catch (_: SecurityException) {
            stopSelf(startId)
            return START_NOT_STICKY
        } catch (_: IllegalStateException) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        serviceRunning.value = true
        if (sampler?.isActive != true) {
            val provider = AndroidTripLocationProvider(applicationContext, requireAccurateFix = true)
            sampler = scope.launch {
                while (isActive) {
                    val started = SystemClock.elapsedRealtime()
                    readings.emit(provider.currentPosition())
                    delay((ROAD_FIX_INTERVAL - (SystemClock.elapsedRealtime() - started)).coerceAtLeast(0))
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        serviceRunning.value = false
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun trackingNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.route_gps_service), NotificationManager.IMPORTANCE_LOW),
            )
            Notification.Builder(this, CHANNEL)
        } else Notification.Builder(this)
        val openTrip = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return builder.setSmallIcon(R.drawable.ic_tab_nearby)
            .setContentTitle(getString(R.string.route_gps_service))
            .setContentIntent(openTrip)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL = "road_tracking"
        private const val NOTIFICATION_ID = 7321
        private val readings = MutableSharedFlow<PositionResult>()
        val fixes = readings.asSharedFlow()
        private val serviceRunning = MutableStateFlow(false)
        val running = serviceRunning.asStateFlow()

        fun start(context: Context): Boolean = try {
            ContextCompat.startForegroundService(context, Intent(context, RoadLocationService::class.java))
            true
        } catch (_: IllegalStateException) {
            false
        } catch (_: SecurityException) {
            false
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RoadLocationService::class.java))
        }
    }
}
