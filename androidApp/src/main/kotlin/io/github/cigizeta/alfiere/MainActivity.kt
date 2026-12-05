package io.github.cigizeta.alfiere

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.core.net.toUri
import io.github.cigizeta.alfiere.ui.App
import io.github.cigizeta.alfiere.ui.Platform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class MainActivity : ComponentActivity() {
    // The battery request waits for the notification prompt's answer: two system dialogs at once
    // would hide one behind the other.
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        askBatteryOnce()
    }

    // Bumped at each return to the foreground (a check) and at each notification tap (Radar tab).
    private val opened = MutableStateFlow(0)
    private val showRadar = MutableStateFlow(0)
    private var resumedOnce = false

    // Resumed: the 5-minute checks run.
    private val visible = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Phones portrait only (the developer, 2026-11-29): in landscape the bars and the header
        // leave room for about two rows. Tablets and unfolded foldables (smallest width 600 dp
        // and up) rotate freely: they are tall enough either way, and the shared UI's content
        // width limit keeps them tidy. Decided here, not in the manifest, because a manifest lock
        // also binds tablets before Android 16. A foldable unfolding is a configuration change,
        // which recreates the activity and so decides again.
        requestedOrientation =
            if (resources.configuration.smallestScreenWidthDp < 600) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        // alfiere draws behind the status and navigation bars (Android 15 and later always do);
        // this makes their icons dark on the light theme and light on the dark one, following the
        // system's dark mode as the app's colours do. Without it the clock was white on white.
        enableEdgeToEdge()
        // With three-button navigation Android lays a translucent white strip behind the buttons;
        // without it, the bottom bar's colour runs to the screen's edge under them, and the
        // buttons, dark on the light theme, stay readable on it.
        window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        Radar.schedule(this)
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            askBatteryOnce()
        }

        val context = applicationContext
        // Short, in the phone's own format, so "Last checked at" keeps one line beside the button:
        // the time alone for today, else the date too. No time zone: a phone shows local time.
        val timeOnly = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        val dateAndTime = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
        val platform = object : Platform {
            override val store = Radar.store(context)
            override suspend fun checkNow() = Radar.check(context, background = false)
            override val opened = this@MainActivity.opened
            override val visible = this@MainActivity.visible
            override fun timestamp(at: Long): String {
                val time = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
                val today = time.toLocalDate() == LocalDate.now(time.zone)
                return (if (today) timeOnly else dateAndTime).format(time)
            }
            override val refreshes = Radar.updates
            override val showRadar = this@MainActivity.showRadar
            override val phoneLayout = true
        }
        setContent { App(platform) }
    }

    /**
     * With the screen off, Doze defers the background checks to maintenance windows an hour and
     * more apart, so an event could start and end unseen. An exemption from battery optimisation
     * keeps them close to every 15 minutes. Asked once: a refusal is remembered, and the user can
     * still change it in the system's settings. Lint's BatteryLife warns of a Google Play policy;
     * alfiere is not on Google Play.
     */
    @SuppressLint("BatteryLife")
    private fun askBatteryOnce() {
        val prefs = getSharedPreferences("prompts", MODE_PRIVATE)
        if (prefs.getBoolean("battery-asked", false)) return
        if (getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)) return
        prefs.edit { putBoolean("battery-asked", true) }
        runCatching {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:$packageName".toUri()))
        }
    }

    override fun onNewIntent(intent: Intent) {
        // Tapping the notification while alfiere is open: show the Radar tab (onResume checks).
        super.onNewIntent(intent)
        showRadar.update { it + 1 }
    }

    override fun onResume() {
        super.onResume()
        visible.value = true
        // The first resume follows onCreate, whose start already runs a check.
        if (resumedOnce) opened.update { it + 1 } else resumedOnce = true
    }

    override fun onPause() {
        visible.value = false
        super.onPause()
    }
}
