package io.github.cigizeta.alfiere

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.cigizeta.alfiere.core.checker.Checker
import io.github.cigizeta.alfiere.core.checker.Delivery
import io.github.cigizeta.alfiere.core.checker.Notifier
import io.github.cigizeta.alfiere.core.checker.SourceReport
import io.github.cigizeta.alfiere.core.state.NOTIFICATION_TITLE
import io.github.cigizeta.alfiere.core.state.PlayingGame
import io.github.cigizeta.alfiere.core.state.notificationCount
import io.github.cigizeta.alfiere.core.state.notificationNames
import io.github.cigizeta.alfiere.core.http.Http
import io.github.cigizeta.alfiere.core.store.Store
import io.github.cigizeta.alfiere.core.store.androidStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.TimeUnit

/**
 * The "Events" channel, high importance so its notifications pop up. Android never raises an
 * existing channel's importance, so it has a new id; [OLD_CHANNEL], the default-importance one
 * before it, is deleted.
 */
private const val CHANNEL = "events-popup"
private const val OLD_CHANNEL = "events"
private const val WORK = "alfiere-check"

/** One store per process: the activity and the worker share it. */
object Radar {
    @Volatile private var store: Store? = null

    fun store(context: Context): Store =
        store ?: synchronized(this) { store ?: androidStore(context).also { store = it } }

    /** Bumped after each background check, so an open activity rereads the database. */
    val updates = MutableStateFlow(0)

    /**
     * One check. [background] marks the worker's, which pops up a new game and which an open
     * activity is told about; otherwise the user pulled the Radar down, and a new game only
     * updates a notification still showing.
     */
    suspend fun check(context: Context, background: Boolean): List<SourceReport> {
        val store = store(context)
        val http = Http(store)
        val notifier = AndroidNotifier(context.applicationContext)
        return try {
            // The activity's checks are the user's (a pull): a new game does not pop up.
            Checker(store, http, notifier, System::currentTimeMillis).check(manual = !background)
        } finally {
            http.close()
            if (background) updates.update { it + 1 }
        }
    }

    /**
     * The background job, every 15 minutes (WorkManager's minimum; Doze may still space the runs
     * further). UPDATE changes an already scheduled job's interval, an older hourly one included,
     * without restarting its period.
     */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<CheckWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}

class CheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        // A failing source is recorded by the checker itself; the next run tries again.
        runCatching { Radar.check(applicationContext, background = true) }
        return Result.success()
    }
}

/**
 * alfiere's one notification on the "Events" channel: the watched names playing now, on the one
 * line a collapsed notification shows, with "N engines" in the header. No expanded style: the
 * games are on the Radar. A new game pops it up from the top; games ending update it silently,
 * or remove it when none is left. Tapping opens alfiere's Radar screen (or shows it, if open); a
 * swipe dismisses it, and it stays dismissed until the next new game.
 */
class AndroidNotifier(private val context: Context) : Notifier {
    private val manager get() = context.getSystemService(NotificationManager::class.java)

    override fun show(games: List<PlayingGame>, delivery: Delivery) {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = manager
        if (delivery == Delivery.UPDATE && manager.activeNotifications.none { it.id == NOTIFICATION_ID }) return
        manager.deleteNotificationChannel(OLD_CHANNEL)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Events", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(NOTIFICATION_TITLE)
            .setContentText(notificationNames(games))
            .setSubText(notificationCount(games))
            .setContentIntent(open)
            .setAutoCancel(true)
        if (delivery != Delivery.POP_UP) {
            // No pop-up, no sound, even on the high-importance channel and for a first post: a
            // notification in a group that alerts only for its summary never alerts, and alfiere
            // posts no summary. (AndroidX's setSilent does the same.)
            builder.setGroup(QUIET_GROUP).setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY).setOnlyAlertOnce(true)
        }
        manager.notify(NOTIFICATION_ID, builder.build())
    }

    override fun clear() {
        manager.cancel(NOTIFICATION_ID)
    }

    private companion object {
        const val NOTIFICATION_ID = 1
        const val QUIET_GROUP = "quiet"
    }
}
