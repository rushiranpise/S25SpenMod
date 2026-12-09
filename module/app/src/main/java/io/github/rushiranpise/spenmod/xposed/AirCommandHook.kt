package io.github.rushiranpise.spenmod.xposed

import android.app.KeyguardManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import io.github.rushiranpise.spenmod.settings.Gesture
import io.github.rushiranpise.spenmod.settings.SettingsBridge
import io.github.rushiranpise.spenmod.settings.SpenAction
import io.github.rushiranpise.spenmod.settings.SpenConfig
import java.util.concurrent.Executors

/**
 * Hooks the two services the Samsung framework starts for the pen button.
 *
 * AirCommandUiService: started with cause="button_pressed" after a short hover-button press.
 * The module counts consecutive starts and resolves single / double / triple / quad presses.
 *
 * DoubleTapLaunchService: started for hold-button + double-tap-screen (Samsung's stock
 * double-tap gesture).
 *
 * Both services run in AirCommand's privileged process, so actions inherit AirCommand's
 * INJECT_EVENTS, MEDIA_CONTENT_CONTROL, START_ACTIVITIES_FROM_BACKGROUND, STATUS_BAR_SERVICE,
 * DEVICE_POWER and related permissions.
 */
object AirCommandHook {

    const val PACKAGE = "com.samsung.android.service.aircommand"

    private const val TAG = "SpenMod"
    private const val AIR_COMMAND_UI_SERVICE =
        "com.samsung.android.service.aircommand.svc.aircommandui.AirCommandUiService"
    private const val DOUBLE_TAP_SERVICE =
        "com.samsung.android.service.aircommand.svc.doubletap.DoubleTapLaunchService"

    /**
     * SpenGestureManagerService refuses to start AirCommandUiService when less than 400 ms have
     * passed since the previous start ("Can not start AirCommandUiService. #3"). Keeping the
     * detection window above that lets the user chain deliberate presses, while a single press
     * only waits for this window when multi-press is configured.
     */
    private const val MULTI_PRESS_TIMEOUT_MS = 700L

    // Key injection via Instrumentation is public API but must not run on the main thread.
    // AirCommand calls onStartCommand on its main thread, so actions run here instead.
    private val worker = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "SpenModAction").apply { isDaemon = true }
    }

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    private var pressCount = 0
    private var pressContext: Context? = null
    private val flushRunnable = Runnable { flushPresses() }

    fun install(classLoader: ClassLoader) {
        hookAirCommandService(classLoader)
        hookDoubleTapService(classLoader)
    }

    private fun hookAirCommandService(classLoader: ClassLoader) {
        val clazz = XposedHelpers.findClass(AIR_COMMAND_UI_SERVICE, classLoader)
        XposedHelpers.findAndHookMethod(
            clazz,
            "onStartCommand",
            Intent::class.java,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    try {
                        handleAirCommandStart(param)
                    } catch (t: Throwable) {
                        XposedBridge.log(
                            "SpenMod: press hook error: ${t.stackTraceToString()}",
                        )
                    }
                }
            },
        )
    }

    private fun hookDoubleTapService(classLoader: ClassLoader) {
        val clazz = XposedHelpers.findClass(DOUBLE_TAP_SERVICE, classLoader)
        XposedHelpers.findAndHookMethod(
            clazz,
            "onStartCommand",
            Intent::class.java,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    try {
                        handleDoubleTapStart(param)
                    } catch (t: Throwable) {
                        XposedBridge.log(
                            "SpenMod: double-tap hook error: ${t.stackTraceToString()}",
                        )
                    }
                }
            },
        )
    }

    private fun handleAirCommandStart(param: XC_MethodHook.MethodHookParam) {
        val service = param.thisObject as? Service ?: return
        val intent = param.args.getOrNull(0) as? Intent ?: return
        val startId = param.args.getOrNull(2) as? Int ?: 0

        // Internal request from ActionExecutor.openAirCommand: let stock AirCommand handle it.
        if (intent.getBooleanExtra("spenmod_bypass", false)) return
        // Only the global pen-button path. Floating icon, pen insert, settings and all other
        // causes must continue to stock AirCommand.
        if (intent.getStringExtra("cause") != "button_pressed") return

        val config = SettingsBridge.config(service) ?: return
        if (!config.enabled) return

        if (!config.multiPressEnabled) {
            dispatchImmediateSingle(service, startId, param, config)
            return
        }

        // Consume now so stock AirCommand does not open the panel while the module waits to see
        // whether another press follows.
        consume(service, startId, param)
        pressContext = service.applicationContext ?: service
        pressCount = (pressCount + 1).coerceAtMost(4)
        mainHandler.removeCallbacks(flushRunnable)
        mainHandler.postDelayed(flushRunnable, MULTI_PRESS_TIMEOUT_MS)
        XposedBridge.log("SpenMod: button press $pressCount")
    }

    private fun dispatchImmediateSingle(
        service: Service,
        startId: Int,
        param: XC_MethodHook.MethodHookParam,
        config: SpenConfig,
    ) {
        val resolved = resolve(service, Gesture.SINGLE, config)
        when (resolved.action) {
            // Stock AirCommandUiService opens the panel; let its start run.
            SpenAction.STOCK, SpenAction.AIR_COMMAND -> return
            SpenAction.NONE -> consume(service, startId, param)
            else -> {
                consume(service, startId, param)
                executeOnWorker(service, resolved, config)
            }
        }
    }

    private fun flushPresses() {
        val count = pressCount
        pressCount = 0
        val context = pressContext ?: return
        if (count <= 0) return

        val gesture = Gesture.forPressCount(count)
        val config = SettingsBridge.config(context)
        if (config == null || !config.enabled) {
            if (gesture == Gesture.SINGLE) {
                worker.execute { ActionExecutor.openAirCommand(context) }
            }
            return
        }

        val resolved = resolve(context, gesture, config)
        when (resolved.action) {
            SpenAction.STOCK -> {
                // Count gestures have no stock behavior; a single press opens the panel.
                if (gesture == Gesture.SINGLE) {
                    worker.execute { ActionExecutor.openAirCommand(context) }
                }
            }

            SpenAction.NONE -> Unit
            SpenAction.AIR_COMMAND -> worker.execute {
                ActionExecutor.openAirCommand(context)
            }

            else -> executeOnWorker(context, resolved, config)
        }
    }

    private fun handleDoubleTapStart(param: XC_MethodHook.MethodHookParam) {
        val service = param.thisObject as? Service ?: return
        val intent = param.args.getOrNull(0) as? Intent ?: return
        val startId = param.args.getOrNull(2) as? Int ?: 0

        if (intent.getBooleanExtra("spenmod_bypass", false)) return

        val config = SettingsBridge.config(service) ?: return
        if (!config.enabled) return

        val resolved = resolve(service, Gesture.DOUBLE, config)
        when (resolved.action) {
            SpenAction.STOCK -> return
            SpenAction.AIR_COMMAND -> {
                ActionExecutor.openAirCommand(service)
                consume(service, Gesture.DOUBLE, startId, param)
            }

            else -> {
                // Preserve Samsung's lock-state safety checks. If the device is locked, let the
                // stock service make the decision instead of injecting keys or launching apps.
                val keyguard = service.getSystemService(KeyguardManager::class.java)
                if (keyguard?.isKeyguardLocked == true) return
                if (resolved.action == SpenAction.NONE) {
                    consume(service, Gesture.DOUBLE, startId, param)
                } else {
                    consume(service, Gesture.DOUBLE, startId, param)
                    executeOnWorker(service, resolved, config)
                }
            }
        }
    }

    private fun resolve(
        context: Context,
        gesture: Gesture,
        config: SpenConfig,
    ): ResolvedAction {
        var action = config.action(gesture)
        var packageName = config.packageName(gesture)
        var url = config.url(gesture)

        if (action == SpenAction.DYNAMIC) {
            val decision = DynamicResolver.resolve(
                context,
                config,
                gesture,
                packageName,
                url,
            )
            action = decision.action
            packageName = decision.packageName
            url = decision.url
        }

        return ResolvedAction(action, packageName, url)
    }

    private fun executeOnWorker(
        context: Context,
        resolved: ResolvedAction,
        config: SpenConfig,
    ) {
        val app = context.applicationContext ?: context
        worker.execute {
            val executed = try {
                ActionExecutor.execute(
                    context = app,
                    action = resolved.action,
                    packageName = resolved.packageName,
                    url = resolved.url,
                    toastFeedback = config.toastFeedback,
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Action ${resolved.action.id} failed", t)
                false
            }
            if (!executed) {
                ActionExecutor.toast(
                    app,
                    "S Pen Mod: ${resolved.action.label} failed",
                    config.toastFeedback,
                )
            }
        }
    }

    private fun consume(
        service: Service,
        gesture: Gesture,
        startId: Int,
        param: XC_MethodHook.MethodHookParam,
    ) {
        if (gesture == Gesture.DOUBLE) {
            service.stopSelf()
        } else {
            service.stopSelfResult(startId)
        }
        // Skip the original onStartCommand entirely.
        param.result = Service.START_NOT_STICKY
        XposedBridge.log("SpenMod: consumed ${gesture.keyPrefix} gesture")
    }

    private fun consume(
        service: Service,
        startId: Int,
        param: XC_MethodHook.MethodHookParam,
    ) = consume(service, Gesture.SINGLE, startId, param)

    private data class ResolvedAction(
        val action: SpenAction,
        val packageName: String,
        val url: String,
    )
}
