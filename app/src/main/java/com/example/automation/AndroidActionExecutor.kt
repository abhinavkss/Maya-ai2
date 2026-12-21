package com.example.automation

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import com.example.core.MayaActionStep
import com.example.core.MayaActionType
import com.example.core.StepExecutionReport
import kotlinx.coroutines.delay

private const val TAG = "MayaActionExecutor"

class AndroidActionExecutor(private val context: Context) {

    private var torchEnabled = false

    private val knownAppPackages = mapOf(
        "youtube" to "com.google.android.youtube",
        "chrome" to "com.android.chrome",
        "browser" to "com.android.chrome",
        "whatsapp" to "com.whatsapp",
        "instagram" to "com.instagram.android",
        "insta" to "com.instagram.android",
        "spotify" to "com.spotify.music",
        "telegram" to "org.telegram.messenger",
        "maps" to "com.google.android.apps.maps",
        "google maps" to "com.google.android.apps.maps",
        "gmail" to "com.google.android.gm",
        "mail" to "com.google.android.gm",
        "play store" to "com.android.vending",
        "playstore" to "com.android.vending"
    )

    suspend fun executeSteps(
        steps: List<MayaActionStep>,
        onMemorySave: suspend (title: String, content: String, isTask: Boolean) -> Unit
    ): List<StepExecutionReport> {
        val reports = mutableListOf<StepExecutionReport>()
        for (step in steps) {
            val report = executeSingleStep(step, onMemorySave)
            reports.add(report)
            if (steps.size > 1 && step.delayMs > 0L) {
                delay(step.delayMs.coerceIn(150L, 2000L))
            }
        }
        return reports
    }

    suspend fun executeSingleStep(
        step: MayaActionStep,
        onMemorySave: suspend (title: String, content: String, isTask: Boolean) -> Unit
    ): StepExecutionReport {
        return try {
            when (step.actionType) {
                MayaActionType.NONE, MayaActionType.SPEAK_ONLY ->
                    StepExecutionReport(step, true, "Voice response ready")

                MayaActionType.OPEN_YOUTUBE -> openYouTube(step)

                MayaActionType.SEARCH_YOUTUBE -> searchYouTube(step)

                MayaActionType.OPEN_APP -> launchAppByName(step)

                MayaActionType.SEARCH_WEB -> searchWeb(step)

                MayaActionType.OPEN_URL -> openUrl(step)

                MayaActionType.OPEN_SETTINGS -> openSystemSettings(step)

                MayaActionType.SCROLL_DOWN -> runAccessibility(step) { svc ->
                    val ok = svc.scrollScreen(forward = true)
                    ok to if (ok) "Scrolled down" else "Scroll failed"
                }

                MayaActionType.SCROLL_UP -> runAccessibility(step) { svc ->
                    val ok = svc.scrollScreen(forward = false)
                    ok to if (ok) "Scrolled up" else "Scroll failed"
                }

                MayaActionType.CLICK_TEXT -> runAccessibility(step) { svc ->
                    svc.tapByText(step.target.ifBlank { step.text })
                }

                MayaActionType.TYPE_TEXT -> runAccessibility(step) { svc ->
                    svc.typeText(step.target.ifBlank { null }, step.text)
                }

                MayaActionType.NAV_BACK -> runAccessibility(step) { svc ->
                    val ok = svc.performBack()
                    ok to if (ok) "Navigated Back" else "Back action failed"
                }

                MayaActionType.NAV_HOME -> runAccessibility(step) { svc ->
                    val ok = svc.performHome()
                    ok to if (ok) "Navigated Home" else "Home action failed"
                }

                MayaActionType.NAV_RECENTS -> runAccessibility(step) { svc ->
                    val ok = svc.performRecents()
                    ok to if (ok) "Opened Recent Apps" else "Recents failed"
                }

                MayaActionType.OPEN_NOTIFICATIONS -> runAccessibility(step) { svc ->
                    val ok = svc.openNotifications()
                    ok to if (ok) "Opened Notifications" else "Failed to open notifications"
                }

                MayaActionType.READ_SCREEN -> runAccessibility(step) { svc ->
                    val summary = svc.readScreenSummaryText(maxItems = 12)
                    true to summary
                }

                MayaActionType.TOGGLE_FLASHLIGHT -> toggleFlashlight(step)

                MayaActionType.ADJUST_VOLUME -> adjustVolume(step)

                MayaActionType.SET_ALARM -> setAlarm(step)

                MayaActionType.SET_TIMER -> setTimer(step)

                MayaActionType.OPEN_DIALER -> openDialer(step)

                MayaActionType.OPEN_CAMERA -> openCamera(step)

                MayaActionType.BATTERY_STATUS -> {
                    val pct = getBatteryPercentage()
                    StepExecutionReport(step, true, "Battery is at $pct%")
                }

                MayaActionType.SAVE_MEMORY -> {
                    val title = step.target.ifBlank { "Saved Note" }
                    val body = step.text.ifBlank { title }
                    onMemorySave(title, body, false)
                    StepExecutionReport(step, true, "Saved to memory: $title")
                }

                MayaActionType.SAVE_TASK -> {
                    val title = step.target.ifBlank { "Task" }
                    val body = step.text.ifBlank { title }
                    onMemorySave(title, body, true)
                    StepExecutionReport(step, true, "Saved task: $title")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error executing step ${step.actionType}", e)
            StepExecutionReport(step, false, e.localizedMessage ?: "Action failed")
        }
    }

    private fun runAccessibility(
        step: MayaActionStep,
        action: (MayaAccessibilityService) -> Pair<Boolean, String>
    ): StepExecutionReport {
        val service = MayaAccessibilityService.instance
            ?: return StepExecutionReport(
                step = step,
                success = false,
                detail = "Enable MAYA Accessibility Service in Settings to control the screen.",
                needsAccessibilityPermission = true
            )
        val (ok, msg) = action(service)
        return StepExecutionReport(step, ok, msg)
    }

    private fun openYouTube(step: MayaActionStep): StepExecutionReport {
        val pm = context.packageManager
        val launch = pm.getLaunchIntentForPackage("com.google.android.youtube")
        return if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            StepExecutionReport(step, true, "Opened YouTube")
        } else {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
            StepExecutionReport(step, true, "Opened YouTube in browser")
        }
    }

    private fun searchYouTube(step: MayaActionStep): StepExecutionReport {
        val query = step.text.ifBlank { step.target }.trim()
        if (query.isEmpty()) return openYouTube(step)
        val encoded = Uri.encode(query)
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (isPackageInstalled("com.google.android.youtube")) {
                setPackage("com.google.android.youtube")
            }
        }
        context.startActivity(intent)
        return StepExecutionReport(step, true, "Searching YouTube for '$query'")
    }

    private fun searchWeb(step: MayaActionStep): StepExecutionReport {
        val query = step.text.ifBlank { step.target }.trim()
        val url = if (query.isEmpty()) {
            "https://www.google.com"
        } else {
            "https://www.google.com/search?q=${Uri.encode(query)}"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return StepExecutionReport(step, true, if (query.isEmpty()) "Opened browser" else "Searching Google for '$query'")
    }

    private fun openUrl(step: MayaActionStep): StepExecutionReport {
        var url = step.target.ifBlank { step.text }.trim()
        if (url.isBlank()) return StepExecutionReport(step, false, "No URL specified")
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://$url"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return StepExecutionReport(step, true, "Opened $url")
    }

    private fun launchAppByName(step: MayaActionStep): StepExecutionReport {
        val raw = step.target.ifBlank { step.text }.trim()
        val lower = raw.lowercase()

        if (lower.contains("settings") || lower.contains("setting")) {
            return openSystemSettings(step)
        }
        if (lower.contains("camera")) {
            return openCamera(step)
        }

        val pm = context.packageManager
        val knownPkg = knownAppPackages.entries.firstOrNull { lower.contains(it.key) }?.value
        if (knownPkg != null) {
            pm.getLaunchIntentForPackage(knownPkg)?.let { intent ->
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return StepExecutionReport(step, true, "Opened $raw")
            }
        }

        // Dynamic lookup across installed launcher apps
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val match = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            label == lower || label.contains(lower) || lower.contains(label)
        }

        if (match != null) {
            val pkg = match.activityInfo.packageName
            val launch = pm.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return StepExecutionReport(step, true, "Opened ${match.loadLabel(pm)}")
            }
        }

        return StepExecutionReport(step, false, "App '$raw' was not found on this device.")
    }

    private fun openSystemSettings(step: MayaActionStep): StepExecutionReport {
        val target = step.target.lowercase()
        val action = when {
            "wifi" in target || "wi-fi" in target -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" in target -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" in target || "brightness" in target -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" in target || "volume" in target -> Settings.ACTION_SOUND_SETTINGS
            "battery" in target -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "accessibility" in target -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "app" in target -> Settings.ACTION_APPLICATION_SETTINGS
            "location" in target || "gps" in target -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return StepExecutionReport(step, true, "Opened Android Settings")
    }

    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun toggleFlashlight(step: MayaActionStep): StepExecutionReport {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return StepExecutionReport(step, false, "Camera service unavailable")

        val cameraId = manager.cameraIdList.firstOrNull { id ->
            val chars = manager.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return StepExecutionReport(step, false, "Flashlight hardware not available")

        val req = (step.target + " " + step.text).lowercase()
        val desired = when {
            "off" in req || "band" in req -> false
            "on" in req || "chalu" in req || "jala" in req -> true
            else -> !torchEnabled
        }

        manager.setTorchMode(cameraId, desired)
        torchEnabled = desired
        return StepExecutionReport(step, true, if (desired) "Flashlight turned ON" else "Flashlight turned OFF")
    }

    private fun adjustVolume(step: MayaActionStep): StepExecutionReport {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return StepExecutionReport(step, false, "Audio service unavailable")
        val req = (step.target + " " + step.text).lowercase()
        return when {
            "up" in req || "badha" in req || "increase" in req -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                StepExecutionReport(step, true, "Volume increased")
            }
            "down" in req || "kam" in req || "decrease" in req -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                StepExecutionReport(step, true, "Volume decreased")
            }
            "mute" in req || "silent" in req || "chup" in req -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                StepExecutionReport(step, true, "Media muted")
            }
            else -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
                StepExecutionReport(step, true, "Showing volume controls")
            }
        }
    }

    private fun setAlarm(step: MayaActionStep): StepExecutionReport {
        val digits = Regex("(\\d{1,2})(?::(\\d{2}))?").find(step.target + " " + step.text)
        val hour = digits?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 23) ?: 7
        val minute = digits?.groupValues?.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, step.text.ifBlank { "MAYA Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            StepExecutionReport(step, true, String.format("Alarm set for %02d:%02d", hour, minute))
        } else {
            StepExecutionReport(step, false, "No clock app available to set alarms.")
        }
    }

    private fun setTimer(step: MayaActionStep): StepExecutionReport {
        val num = Regex("(\\d+)").find(step.target + " " + step.text)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 5
        val isSeconds = (step.target + " " + step.text).lowercase().contains("sec")
        val seconds = if (isSeconds) num else num * 60
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, "MAYA Timer")
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            StepExecutionReport(step, true, "Timer set for ${if (isSeconds) "$num sec" else "$num min"}")
        } else {
            StepExecutionReport(step, false, "No clock app available to set timers.")
        }
    }

    private fun openDialer(step: MayaActionStep): StepExecutionReport {
        val phone = step.target.filter { it.isDigit() || it == '+' }
        val uri = if (phone.isNotBlank()) Uri.parse("tel:$phone") else Uri.parse("tel:")
        val intent = Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return StepExecutionReport(step, true, if (phone.isNotBlank()) "Opened dialer with $phone" else "Opened dialer")
    }

    private fun openCamera(step: MayaActionStep): StepExecutionReport {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            StepExecutionReport(step, true, "Opened Camera")
        } else {
            StepExecutionReport(step, false, "Camera app not available")
        }
    }

    fun getBatteryPercentage(): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return -1
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    fun isPackageInstalled(pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: Exception) {
        false
    }
}
