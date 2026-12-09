package io.github.rushiranpise.spenmod.xposed

import android.app.Instrumentation
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.widget.Toast
import de.robv.android.xposed.XposedHelpers
import io.github.rushiranpise.spenmod.settings.SpenAction
import io.github.rushiranpise.spenmod.settings.SpenSettings
import io.github.rushiranpise.spenmod.settings.SpenSettingsProvider

/** Executes one configured action inside AirCommand's privileged process. */
object ActionExecutor {

    private const val TAG = "SpenMod"
    private const val AIRCOMMAND_PACKAGE = "com.samsung.android.service.aircommand"
    private const val AIRCOMMAND_UI_SERVICE =
        "com.samsung.android.service.aircommand.svc.aircommandui.AirCommandUiService"
    private const val CAMERA_PACKAGE = "com.sec.android.app.camera"
    private const val SMARTCAPTURE_PACKAGE = "com.samsung.android.app.smartcapture"
    private const val NOTES_PACKAGE = "com.samsung.android.app.notes"
    private const val MODULE_PACKAGE = "io.github.rushiranpise.spenmod"
    private const val AIRCOMMAND_SETTINGS_ACTION =
        "com.samsung.android.service.aircommand.ACTION_CUSTOM_DOUBLE_TAP_SETTINGS"

    fun execute(
        context: Context,
        action: SpenAction,
        packageName: String,
        url: String,
        toastFeedback: Boolean,
    ): Boolean = when (action) {
        SpenAction.STOCK -> false
        SpenAction.NONE -> true
        SpenAction.DYNAMIC -> false
        SpenAction.AIR_COMMAND -> openAirCommand(context)
        SpenAction.CAMERA_SHUTTER -> injectKey(context, KeyEvent.KEYCODE_CAMERA)
        SpenAction.OPEN_CAMERA -> openCamera(context)
        SpenAction.CAMERA_VIDEO -> openCameraVideo(context)
        SpenAction.NEW_NOTE -> newNote(context)
        SpenAction.PLAY_PAUSE -> injectKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        SpenAction.NEXT_TRACK -> injectKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
        SpenAction.PREVIOUS_TRACK -> injectKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        SpenAction.MEDIA_STOP -> injectKey(context, KeyEvent.KEYCODE_MEDIA_STOP)
        SpenAction.MEDIA_REWIND -> injectKey(context, KeyEvent.KEYCODE_MEDIA_REWIND)
        SpenAction.MEDIA_FAST_FORWARD -> injectKey(context, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
        SpenAction.VOLUME_UP -> injectKey(context, KeyEvent.KEYCODE_VOLUME_UP)
        SpenAction.VOLUME_DOWN -> injectKey(context, KeyEvent.KEYCODE_VOLUME_DOWN)
        SpenAction.VOLUME_MUTE -> injectKey(context, KeyEvent.KEYCODE_VOLUME_MUTE)
        SpenAction.BLUETOOTH_TOGGLE -> toggleBluetooth(context, toastFeedback)
        SpenAction.AUTO_ROTATE_TOGGLE -> toggleAutoRotate(context, toastFeedback)
        SpenAction.AUTO_BRIGHTNESS_TOGGLE -> toggleAutoBrightness(context, toastFeedback)
        SpenAction.BRIGHTNESS_UP -> adjustBrightness(context, true, toastFeedback)
        SpenAction.BRIGHTNESS_DOWN -> adjustBrightness(context, false, toastFeedback)
        SpenAction.BACK -> injectKey(context, KeyEvent.KEYCODE_BACK)
        SpenAction.HOME -> injectKey(context, KeyEvent.KEYCODE_HOME)
        SpenAction.RECENTS -> injectKey(context, KeyEvent.KEYCODE_APP_SWITCH)
        SpenAction.NOTIFICATIONS -> expandNotifications(context)
        SpenAction.QUICK_SETTINGS -> expandQuickSettings(context)
        SpenAction.PAGE_UP -> injectKey(context, KeyEvent.KEYCODE_PAGE_UP)
        SpenAction.PAGE_DOWN -> injectKey(context, KeyEvent.KEYCODE_PAGE_DOWN)
        SpenAction.VOICE_ASSISTANT -> voiceAssistant(context)
        SpenAction.SCREEN_OFF -> screenOff(context)
        SpenAction.TORCH -> toggleTorch(context, toastFeedback)
        SpenAction.SCREENSHOT -> {
            ScreenshotTaker.captureAsync(context, toastFeedback)
            true
        }
        SpenAction.SMART_SELECT -> smartSelect(context)
        SpenAction.SCREEN_WRITE -> screenWrite(context)
        SpenAction.TRANSLATE -> openTranslate(context)
        SpenAction.MAGNIFY -> openMagnify(context)
        SpenAction.SCREEN_RECORD -> startScreenRecorder(context)

        SpenAction.LAUNCH_APP -> launchPackage(context, packageName, toastFeedback)
        SpenAction.OPEN_URL -> openUrl(context, url)
        SpenAction.OPEN_SETTINGS -> start(
            context,
            Intent(Settings.ACTION_SETTINGS),
        )
        SpenAction.WIFI_PANEL -> openPanel(context, Settings.Panel.ACTION_WIFI)
        SpenAction.BLUETOOTH_PANEL -> start(
            context,
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
        )
        SpenAction.VOLUME_PANEL -> openPanel(context, Settings.Panel.ACTION_VOLUME)
        SpenAction.MEDIA_OUTPUT_PANEL -> openPanel(
            context,
            "com.android.settings.panel.action.MEDIA_OUTPUT",
        )

        SpenAction.OPEN_AIRCOMMAND_SETTINGS -> openAirCommandSettings(context)
        SpenAction.OPEN_APP_INFO -> openAppInfo(context)
        SpenAction.OPEN_MODULE -> launchPackage(context, MODULE_PACKAGE, toastFeedback)
    }

    fun openAirCommand(context: Context): Boolean {
        val metrics = context.resources.displayMetrics
        val intent = Intent()
            .setClassName(AIRCOMMAND_PACKAGE, AIRCOMMAND_UI_SERVICE)
            .putExtra("cause", "button_pressed")
            .putExtra("spenmod_bypass", true)
            .putExtra("direction", "right")
            .putExtra("button_press_x", metrics.widthPixels / 2)
            .putExtra("button_press_y", metrics.heightPixels / 2)
        return try {
            context.startService(intent)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Could not open Air Command: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    fun toast(context: Context, message: String, enabled: Boolean) {
        if (!enabled) return
        val app = context.applicationContext ?: context
        Handler(Looper.getMainLooper()).post {
            try {
                Toast.makeText(app, message, Toast.LENGTH_SHORT).show()
            } catch (_: Throwable) {
                // A toast failure must never affect the action.
            }
        }
    }

    private fun injectKey(context: Context, keyCode: Int): Boolean {
        val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
            ?: return false
        val now = SystemClock.uptimeMillis()
        val down = KeyEvent(
            now,
            now,
            KeyEvent.ACTION_DOWN,
            keyCode,
            0,
            0,
            -1,
            0,
            0,
            InputDevice.SOURCE_KEYBOARD,
        )
        val up = KeyEvent(
            now,
            now,
            KeyEvent.ACTION_UP,
            keyCode,
            0,
            0,
            -1,
            0,
            0,
            InputDevice.SOURCE_KEYBOARD,
        )

        // Public Instrumentation path first. It uses AirCommand's INJECT_EVENTS permission.
        try {
            val instrumentation = Instrumentation()
            instrumentation.sendKeySync(down)
            instrumentation.sendKeySync(up)
            return true
        } catch (t: Throwable) {
            Log.w(
                TAG,
                "Instrumentation key injection failed for $keyCode: " +
                    "${t.javaClass.simpleName}: ${t.message}",
            )
        }

        // Reflection fallback for framework variants where Instrumentation is restricted.
        try {
            val first = XposedHelpers.callMethod(inputManager, "injectInputEvent", down, 0)
                as? Boolean ?: false
            val second = XposedHelpers.callMethod(inputManager, "injectInputEvent", up, 0)
                as? Boolean ?: false
            if (first && second) return true
            Log.w(TAG, "injectInputEvent returned false for key $keyCode")
        } catch (t: Throwable) {
            Log.w(TAG, "Key injection failed for $keyCode: ${t.javaClass.simpleName}: ${t.message}")
        }

        // Last resort: the platform input command under AirCommand's UID.
        return try {
            val process = ProcessBuilder("/system/bin/input", "keyevent", keyCode.toString())
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)
            if (!finished) process.destroyForcibly()
            finished && process.exitValue() == 0
        } catch (t: Throwable) {
            Log.w(TAG, "Shell key injection failed for $keyCode: ${t.javaClass.simpleName}")
            false
        }
    }

    private fun launchPackage(context: Context, packageName: String, toastFeedback: Boolean): Boolean {
        if (packageName.isBlank()) {
            toast(context, "No app selected", toastFeedback)
            return false
        }
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null) {
            toast(context, "App is not installed", toastFeedback)
            return false
        }
        return start(context, intent)
    }

    private fun openCamera(context: Context): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(CAMERA_PACKAGE)
        if (launch != null && start(context, launch)) return true
        return start(
            context,
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        )
    }

    private fun openCameraVideo(context: Context): Boolean =
        start(context, Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA))

    private fun newNote(context: Context): Boolean {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(
                NOTES_PACKAGE,
                "com.samsung.android.app.notes.memolist.MemoListActivity",
            )
            .putExtra("MEMO_WIDGET_ACTION", "NEW_MEMO_WRITING_OPEN")
        return start(context, intent)
    }

    private fun toggleBluetooth(context: Context, toastFeedback: Boolean): Boolean {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)
            ?.adapter ?: return false
        return try {
            val enable = !adapter.isEnabled
            @Suppress("DEPRECATION")
            val ok = if (enable) adapter.enable() else adapter.disable()
            if (ok) {
                toast(context, if (enable) "Bluetooth on" else "Bluetooth off", toastFeedback)
            }
            ok
        } catch (t: Throwable) {
            Log.w(TAG, "Bluetooth toggle failed: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    private fun toggleAutoRotate(context: Context, toastFeedback: Boolean): Boolean = try {
        val resolver = context.contentResolver
        val enabled = Settings.System.getInt(
            resolver,
            Settings.System.ACCELEROMETER_ROTATION,
            0,
        ) == 1
        val next = if (enabled) 0 else 1
        val ok = Settings.System.putInt(resolver, Settings.System.ACCELEROMETER_ROTATION, next)
        if (ok) {
            toast(context, if (next == 1) "Auto-rotate on" else "Auto-rotate off", toastFeedback)
        }
        ok
    } catch (t: Throwable) {
        Log.w(TAG, "Auto-rotate toggle failed: ${t.javaClass.simpleName}: ${t.message}")
        false
    }

    private fun toggleAutoBrightness(context: Context, toastFeedback: Boolean): Boolean = try {
        val resolver = context.contentResolver
        val automatic = Settings.System.getInt(
            resolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        val next = if (automatic) {
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        } else {
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }
        val ok = Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, next)
        if (ok) {
            toast(
                context,
                if (automatic) "Auto-brightness off" else "Auto-brightness on",
                toastFeedback,
            )
        }
        ok
    } catch (t: Throwable) {
        Log.w(TAG, "Auto-brightness toggle failed: ${t.javaClass.simpleName}: ${t.message}")
        false
    }

    private fun adjustBrightness(
        context: Context,
        brighter: Boolean,
        toastFeedback: Boolean,
    ): Boolean = try {
        val resolver = context.contentResolver
        val current = Settings.System.getInt(
            resolver,
            Settings.System.SCREEN_BRIGHTNESS,
            128,
        )
        val next = (if (brighter) current + 26 else current - 26).coerceIn(1, 255)
        val ok = Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, next)
        if (ok) {
            toast(context, "Brightness ${next * 100 / 255}%", toastFeedback)
        }
        ok
    } catch (t: Throwable) {
        Log.w(TAG, "Brightness change failed: ${t.javaClass.simpleName}: ${t.message}")
        false
    }

    private fun voiceAssistant(context: Context): Boolean =
        start(context, Intent(Intent.ACTION_ASSIST)) ||
            start(context, Intent(Intent.ACTION_VOICE_COMMAND))

    private fun openPanel(context: Context, action: String): Boolean =
        start(context, Intent(action))

    private fun smartSelect(context: Context): Boolean {
        val action = "com.sec.spen.smartselect.SMART_SELECT_PLUS_SERVICE"
        if (start(
                context,
                Intent(action).setClassName(
                    SMARTCAPTURE_PACKAGE,
                    "com.samsung.android.app.aiassist.controller.AiAssistSelectionHandler",
                ),
            )
        ) {
            return true
        }
        return start(
            context,
            Intent(action).setClassName(
                SMARTCAPTURE_PACKAGE,
                "com.samsung.android.app.aiassist.controller.AiAssistSmartSelectActivity",
            ),
        )
    }

    private fun screenWrite(context: Context): Boolean = try {
        context.startService(
            Intent("com.sec.spen.flashannotate.FLASH_ANNOTATE_ANIMATION_SERVICE")
                .setClassName(
                    SMARTCAPTURE_PACKAGE,
                    "com.samsung.android.app.smartcapture.screenwriter.capture.ScreenWriterService",
                ),
        )
        context.sendBroadcast(
            Intent("com.android.server.smartclip.GAC_RAKEINSERVICE").putExtra("selectIndex", 2),
        )
        true
    } catch (t: Throwable) {
        Log.w(TAG, "Screen write failed: ${t.javaClass.simpleName}: ${t.message}")
        false
    }

    private fun openTranslate(context: Context): Boolean = startForegroundService(
        context,
        "com.samsung.android.service.airviewdictionary",
        "com.samsung.android.service.airviewdictionary.AirViewDictionaryService",
        "com.samsung.android.service.airviewdictionary.START",
    )

    private fun openMagnify(context: Context): Boolean = startForegroundService(
        context,
        "com.samsung.android.app.readingglass",
        "com.samsung.android.app.readingglass.ReadingGlassService",
        "com.samsung.android.app.readingglass.START",
    )

    private fun startScreenRecorder(context: Context): Boolean = startForegroundService(
        context,
        SMARTCAPTURE_PACKAGE,
        "com.samsung.android.app.screenrecorder.ScreenRecorderService",
        "com.samsung.android.app.screenrecorder.ACTION_START",
    )

    private fun startForegroundService(
        context: Context,
        packageName: String,
        className: String,
        action: String,
    ): Boolean = try {
        context.startForegroundService(Intent(action).setClassName(packageName, className))
        true
    } catch (t: Throwable) {
        Log.w(TAG, "Could not start $className: ${t.javaClass.simpleName}: ${t.message}")
        false
    }

    private fun openUrl(context: Context, url: String): Boolean {
        if (url.isBlank()) return false
        val parsed = Uri.parse(url)
        val target = if (parsed.scheme.isNullOrBlank()) Uri.parse("https://$url") else parsed
        return start(context, Intent(Intent.ACTION_VIEW, target))
    }

    private fun openAirCommandSettings(context: Context): Boolean {
        val intent = Intent(AIRCOMMAND_SETTINGS_ACTION)
            .setPackage(AIRCOMMAND_PACKAGE)
        if (start(context, intent)) return true
        return openAppInfo(context)
    }

    private fun openAppInfo(context: Context): Boolean = start(
        context,
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$AIRCOMMAND_PACKAGE"),
        ),
    )

    private fun start(context: Context, intent: Intent): Boolean = try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (t: Throwable) {
        Log.w(TAG, "Could not start ${intent.action}: ${t.javaClass.simpleName}: ${t.message}")
        false
    }

    private fun expandNotifications(context: Context): Boolean {
        val statusBar = context.getSystemService(Context.STATUS_BAR_SERVICE) ?: return false
        return try {
            XposedHelpers.callMethod(statusBar, "expandNotificationsPanel")
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Notification shade failed: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    private fun expandQuickSettings(context: Context): Boolean {
        val statusBar = context.getSystemService(Context.STATUS_BAR_SERVICE) ?: return false
        return try {
            XposedHelpers.callMethod(statusBar, "expandSettingsPanel", null as String?)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Quick settings failed, trying notifications: ${t.javaClass.simpleName}")
            try {
                XposedHelpers.callMethod(statusBar, "expandNotificationsPanel")
                true
            } catch (fallback: Throwable) {
                Log.w(TAG, "Notification shade fallback failed: ${fallback.javaClass.simpleName}")
                false
            }
        }
    }

    private fun screenOff(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return false
        return try {
            XposedHelpers.callMethod(powerManager, "goToSleep", SystemClock.uptimeMillis())
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Screen off failed: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    private fun toggleTorch(context: Context, toastFeedback: Boolean): Boolean {
        val uri = Uri.parse("content://${SpenSettings.AUTHORITY}/")
        return try {
            val bundle = context.contentResolver.call(
                uri,
                SpenSettingsProvider.METHOD_TOGGLE_TORCH,
                null,
                null,
            ) ?: return false
            val ok = bundle.getBoolean(SpenSettingsProvider.EXTRA_OK, false)
            if (!ok) {
                val error = bundle.getString(SpenSettingsProvider.EXTRA_ERROR)
                if (error == "permission") {
                    toast(context, "Grant Camera permission in S Pen Mod", toastFeedback)
                } else {
                    toast(context, "Flashlight unavailable", toastFeedback)
                }
                false
            } else {
                val on = bundle.getBoolean(SpenSettingsProvider.EXTRA_ON, false)
                toast(context, if (on) "Flashlight on" else "Flashlight off", toastFeedback)
                true
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Torch bridge failed: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }
}
