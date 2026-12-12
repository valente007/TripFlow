package com.example.tripflow.integration.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import com.example.tripflow.MainActivity
import com.example.tripflow.R
import com.example.tripflow.data.local.ProgressDatabase
import com.example.tripflow.data.local.RoomProgressRepository
import com.example.tripflow.data.local.RoomTripLibrary
import com.example.tripflow.data.local.TripPreferences
import com.example.tripflow.domain.model.RoadMode
import com.example.tripflow.domain.model.ReminderKind
import com.example.tripflow.domain.model.ReminderSettings
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.domain.model.nearbyReminder
import com.example.tripflow.domain.model.dayArrivalReminder
import com.example.tripflow.domain.model.reminderPlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal data class DayArrivalTarget(val tripId: String, val dayId: String) {
    fun uri(): Uri = Uri.Builder().scheme("tripflow").authority("day-arrival")
        .appendPath(tripId).appendPath(dayId).build()

    companion object {
        fun from(intent: Intent?): DayArrivalTarget? {
            val uri = intent?.data ?: return null
            if (uri.scheme != "tripflow" || uri.authority != "day-arrival" || uri.pathSegments.size != 2) return null
            return DayArrivalTarget(uri.pathSegments[0], uri.pathSegments[1])
        }
    }
}
internal interface TripReminders {
    val settings: StateFlow<ReminderSettings>
    val allowed: StateFlow<Boolean>
    suspend fun update(change: ReminderSettings.() -> ReminderSettings)
    suspend fun refresh()
    suspend fun nearby(trip: Trip, position: TripLocation)
    suspend fun waypoint(tripId: String, pointId: String, name: String)
    fun sendTest(): Boolean
}

internal class AndroidTripReminders(private val context: Context) : TripReminders {
    private val preferences = context.getSharedPreferences("trip_reminders", Context.MODE_PRIVATE)
    private val delivered = context.getSharedPreferences("delivered_trip_reminders", Context.MODE_PRIVATE)
    private val notifications = NotificationManagerCompat.from(context)
    init {
        if (Build.VERSION.SDK_INT >= 26 && notifications.getNotificationChannel(LEGACY_CHANNEL) != null) {
            createReminderChannel()
            notifications.deleteNotificationChannel(LEGACY_CHANNEL)
        }
    }

    private val alarm = context.getSystemService(AlarmManager::class.java)
    private val mutableSettings = MutableStateFlow(readSettings())
    private val mutableAllowed = MutableStateFlow(canNotify())
    override val settings = mutableSettings.asStateFlow()
    override val allowed = mutableAllowed.asStateFlow()

    override suspend fun update(change: ReminderSettings.() -> ReminderSettings) {
        scheduling.withLock {
            val settings = readSettings().change()
            preferences.edit().putBoolean("enabled", settings.enabled)
                .putBoolean("bookings", settings.bookings)
                .putBoolean("departures", settings.departures)
                .putBoolean("nearby", settings.nearby)
                .putInt("radius", settings.radiusMeters)
                .putInt("waypoint_radius", settings.waypointRadiusMeters ?: 0)
                .apply {
                    RoadMode.entries.forEach { mode -> putInt("waypoint_radius_${mode.name}", settings.waypointRadii[mode] ?: 0) }
                }
                .apply()
            mutableSettings.value = settings
            if (!settings.enabled) notifications.cancelAll()
        }
        refresh()
    }

    override suspend fun refresh() = withContext(Dispatchers.IO) {
        scheduling.withLock {
            mutableAllowed.value = canNotify()
            val settings = readSettings()
            if (!settings.enabled || !allowed.value) {
                notifications.cancel(ARRIVAL_TAG, 1)
                alarm?.cancel(alarmIntent())
                return@withLock
            }
            try {
                val database = ProgressDatabase.get(context)
                val library = RoomTripLibrary(database, context.filesDir.resolve("trips"))
                val tripPreferences = TripPreferences(context)
                val repository = RoomProgressRepository(database.progressDao())
                val (trip, progress, dayStatuses) = database.withTransaction {
                    val active = library.activeTrip()?.let(tripPreferences::apply) ?: return@withTransaction null
                    Triple(active, repository.load(active.id), repository.loadDayStatuses(active.id))
                } ?: run {
                    notifications.cancel(ARRIVAL_TAG, 1)
                    alarm?.cancel(alarmIntent())
                    return@withLock
                }
                val now = System.currentTimeMillis()
                val existing = delivered.all.filterValues { it is Long && it > now - RETENTION_MS }
                val updates = delivered.edit()
                (delivered.all.keys - existing.keys).forEach(updates::remove)
                val plan = trip.reminderPlan(progress, settings, now, existing.keys)
                plan.due.forEach { reminder ->
                    val title = if (reminder.kind == ReminderKind.BOOKING) R.string.reminder_booking_title
                    else R.string.reminder_departure_title
                    val message = context.getString(R.string.reminder_message, reminder.activity, reminder.localTime)
                    if (post(reminder.id, title, message)) updates.putLong(reminder.id, reminder.startsAt)
                }
                val arrival = trip.dayArrivalReminder(progress, dayStatuses, tripPreferences.followedDay(trip.id), now)
                if (arrival?.id != preferences.getString("arrival_posted", null)) {
                    notifications.cancel(ARRIVAL_TAG, 1)
                }
                val nextArrival = arrival?.takeUnless { it.id in existing }?.let {
                    if (it.at > now) it.at
                    else {
                        val target = DayArrivalTarget(trip.id, it.dayId)
                        val message = context.getString(R.string.reminder_day_arrival_message, it.dayTitle, it.localTime)
                        if (post(ARRIVAL_TAG, R.string.reminder_day_arrival_title, message, target)) {
                            updates.putLong(it.id, it.at)
                            preferences.edit().putString("arrival_posted", it.id).apply()
                        }
                        null
                    }
                }
                updates.apply()
                val next = listOfNotNull(plan.nextAt, nextArrival).minOrNull()
                if (next == null || !canNotify()) alarm?.cancel(alarmIntent())
                else alarm?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarmIntent())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Retry a transient read failure without retaining a stale reminder.
                if (readSettings().enabled && canNotify()) {
                    alarm?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 15 * 60_000L, alarmIntent())
                }
            }
        }
    }

    override suspend fun nearby(trip: Trip, position: TripLocation) {
        scheduling.withLock {
            val now = System.currentTimeMillis()
            val result = trip.nearbyReminder(position, readSettings(), now, preferences.getLong("nearby_last", 0))
                ?: return@withLock
            if (post("nearby", R.string.reminder_nearby_title, result.point.location.name)) {
                preferences.edit().putLong("nearby_last", now).apply()
            }
        }
    }

    override suspend fun waypoint(tripId: String, pointId: String, name: String) {
        scheduling.withLock {
            if (!readSettings().enabled) return@withLock
            val id = "waypoint:${tripId.length}:$tripId:$pointId"
            val now = System.currentTimeMillis()
            if (delivered.getLong(id, 0) > now - RETENTION_MS) return@withLock
            if (post(id, R.string.waypoint_notification, name)) delivered.edit().putLong(id, now).apply()
        }
    }

    override fun sendTest(): Boolean = readSettings().enabled &&
        post("test", R.string.reminder_test_title, context.getString(R.string.reminder_test_body))

    private fun readSettings() = ReminderSettings(
        enabled = preferences.getBoolean("enabled", false),
        bookings = preferences.getBoolean("bookings", true),
        departures = preferences.getBoolean("departures", true),
        nearby = preferences.getBoolean("nearby", false),
        radiusMeters = preferences.getInt("radius", 500),
        waypointRadiusMeters = preferences.getInt("waypoint_radius", 0).takeIf { it in 1..5_000 },
        waypointRadii = RoadMode.entries.mapNotNull { mode ->
            val old = preferences.getInt("waypoint_radius", 0)
            preferences.getInt("waypoint_radius_${mode.name}", old).takeIf { it in 1..5_000 }?.let { mode to it }
        }.toMap(),
    )

    private fun canNotify(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) return false
        if (Build.VERSION.SDK_INT >= 26 &&
            notifications.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
        ) return false
        return notifications.areNotificationsEnabled()
    }

    private fun post(tag: String, title: Int, message: String, arrival: DayArrivalTarget? = null): Boolean {
        if (!canNotify()) return false
        if (Build.VERSION.SDK_INT >= 26) createReminderChannel()
        val openTrip = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .apply { arrival?.let { data = it.uri() } },
            PendingIntent.FLAG_IMMUTABLE,
        )
        return try {
            val builder = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_reminder)
                .setContentTitle(context.getString(title))
                .setContentText(message)
                .setContentIntent(openTrip)
                .setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            if (arrival != null) {
                builder.setStyle(NotificationCompat.BigTextStyle().bigText(message))
                    .addAction(0, context.getString(R.string.reminder_day_arrival_open), openTrip)
            }
            if (Build.VERSION.SDK_INT < 26) {
                builder.setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setDefaults(Notification.DEFAULT_SOUND or Notification.DEFAULT_VIBRATE)
            }
            notifications.notify(tag, 1, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    @RequiresApi(26)
    private fun createReminderChannel() {
        if (notifications.getNotificationChannel(CHANNEL) != null) return
        val legacyBlocked = notifications.getNotificationChannel(LEGACY_CHANNEL)
            ?.importance == NotificationManager.IMPORTANCE_NONE
        val importance = if (legacyBlocked) NotificationManager.IMPORTANCE_NONE else NotificationManager.IMPORTANCE_DEFAULT
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.reminder_settings), importance)
                .apply { enableVibration(true) },
        )
    }

    private fun alarmIntent() = PendingIntent.getBroadcast(
        context, 0, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val ARRIVAL_TAG = "day-arrival"
        const val LEGACY_CHANNEL = "trip_reminders"
        const val CHANNEL = "trip_reminders_standard"
        const val RETENTION_MS = 7 * 24 * 60 * 60_000L
        val scheduling = Mutex()
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8_000) { AndroidTripReminders(context.applicationContext).refresh() }
            } finally {
                pending.finish()
            }
        }
    }
}
