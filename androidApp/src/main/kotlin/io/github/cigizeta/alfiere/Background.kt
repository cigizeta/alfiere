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
import io.github.cigizeta.alfiere.core.checker.Notifier
import io.github.cigizeta.alfiere.core.checker.SourceReport
import io.github.cigizeta.alfiere.core.state.StateChange
import io.github.cigizeta.alfiere.core.state.notificationText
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
     * One check. Every check notifies its changes, the activity's own included: alfiere works
     * through notifications, open or not. [background] marks the worker's, which an open
     * activity is told about.
     */
    suspend fun check(context: Context, background: Boolean): List<SourceReport> {
        val store = store(context)
        val http = Http(store)
        val notifier = AndroidNotifier(context.applicationContext)
        return try {
            Checker(store, http, notifier, System::currentTimeMillis).check()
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
 * A check's changes as one notification on the "Events" channel, popping up from the top;
 * tapping opens alfiere's Radar screen (or shows it, if open); a swipe dismisses. Each check's
 * notification replaces the previous one.
 */
class AndroidNotifier(private val context: Context) : Notifier {
    override fun notify(changes: List<StateChange>) {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.deleteNotificationChannel(OLD_CHANNEL)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Events", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val (title, lines) = notificationText(changes)
        val style = Notification.InboxStyle().also { s -> lines.forEach { s.addLine(it) } }
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(lines.first())
            .setStyle(style)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private companion object {
        const val NOTIFICATION_ID = 1
    }
}
