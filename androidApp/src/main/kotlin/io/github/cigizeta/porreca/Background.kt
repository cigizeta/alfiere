package io.github.cigizeta.porreca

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
import io.github.cigizeta.porreca.core.checker.Checker
import io.github.cigizeta.porreca.core.checker.Notifier
import io.github.cigizeta.porreca.core.checker.SourceReport
import io.github.cigizeta.porreca.core.state.StateChange
import io.github.cigizeta.porreca.core.state.notificationText
import io.github.cigizeta.porreca.core.http.Http
import io.github.cigizeta.porreca.core.store.Store
import io.github.cigizeta.porreca.core.store.androidStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.TimeUnit

private const val CHANNEL = "events"
private const val WORK = "porreca-check"

/** One store per process: the activity and the worker share it. */
object Radar {
    @Volatile private var store: Store? = null

    fun store(context: Context): Store =
        store ?: synchronized(this) { store ?: androidStore(context).also { store = it } }

    /** True while porreca's activity is on screen: checks then notify nothing. */
    @Volatile var foreground: Boolean = false

    /** Bumped after each background check, so an open activity rereads the database. */
    val updates = MutableStateFlow(0)

    /**
     * One check. [background] checks notify, unless porreca is on screen at that moment; the
     * activity's own checks never do, since the Events screen shows what is new.
     */
    suspend fun check(context: Context, background: Boolean): List<SourceReport> {
        val store = store(context)
        val http = Http(store)
        val app = context.applicationContext
        val notifier = Notifier { changes -> if (background && !foreground) AndroidNotifier(app).notify(changes) }
        return try {
            Checker(store, http, notifier, System::currentTimeMillis).check()
        } finally {
            http.close()
            if (background) updates.update { it + 1 }
        }
    }

    /** The hourly job; KEEP leaves an already scheduled one alone. */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<CheckWorker>(1, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}

class CheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        // A failing source is recorded by the checker itself; the next hourly run tries again.
        runCatching { Radar.check(applicationContext, background = true) }
        return Result.success()
    }
}

/**
 * A check's new alerts as one notification on the "Events" channel; tapping opens porreca's
 * Events screen, where the new events are marked; a swipe dismisses. Each check's notification
 * replaces the previous one: the Events screen keeps every event new until opened.
 */
class AndroidNotifier(private val context: Context) : Notifier {
    override fun notify(changes: List<StateChange>) {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Events", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val (title, lines) = notificationText(changes)
        val style = Notification.InboxStyle().also { s -> lines.forEach { s.addLine(it) } }
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_more)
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
