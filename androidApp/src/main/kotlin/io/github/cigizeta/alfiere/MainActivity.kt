package io.github.cigizeta.alfiere

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import io.github.cigizeta.alfiere.ui.App
import io.github.cigizeta.alfiere.ui.HelpItem
import io.github.cigizeta.alfiere.ui.Platform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    // Bumped at each return to the foreground (a check) and at each notification tap (Events tab).
    private val opened = MutableStateFlow(0)
    private val showEvents = MutableStateFlow(0)
    private var resumedOnce = false

    // Resumed: the 5-minute checks run.
    private val visible = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Radar.schedule(this)
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val context = applicationContext
        val logTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")
        val platform = object : Platform {
            override val store = Radar.store(context)
            override suspend fun checkNow() = Radar.check(context, background = false)
            override val opened = this@MainActivity.opened
            override val visible = this@MainActivity.visible
            override fun timestamp(at: Long): String =
                logTime.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
            override val refreshes = Radar.updates
            override val showEvents = this@MainActivity.showEvents
            override val help = listOf(
                HelpItem(
                    "alfiere needs notifications to tell you when a watched engine is playing.",
                    "Notification settings",
                ) { open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)) },
                HelpItem(
                    "If alerts come very late, let alfiere run without battery optimization.",
                    "Battery optimization",
                ) { open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) },
                HelpItem(
                    "If alfiere stops checking after weeks unopened, turn off \"Pause app activity if unused\".",
                    "App info",
                ) { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) },
            )
        }
        setContent { App(platform) }
    }

    override fun onNewIntent(intent: Intent) {
        // Tapping the notification while alfiere is open: show the Events tab (onResume checks).
        super.onNewIntent(intent)
        showEvents.update { it + 1 }
    }

    override fun onResume() {
        super.onResume()
        Radar.foreground = true
        visible.value = true
        // The first resume follows onCreate, whose start already runs a check.
        if (resumedOnce) opened.update { it + 1 } else resumedOnce = true
    }

    override fun onPause() {
        Radar.foreground = false
        visible.value = false
        super.onPause()
    }

    private fun open(intent: Intent) {
        runCatching { startActivity(intent) }
    }
}
