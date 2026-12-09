package io.github.rushiranpise.spenmod.settings

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Log

/** Immutable configuration snapshot used inside the AirCommand process. */
data class SpenConfig(
    val enabled: Boolean,
    val toastFeedback: Boolean,
    val actions: Map<Gesture, SpenAction>,
    val packages: Map<Gesture, String>,
    val urls: Map<Gesture, String>,
    val dynamicFallback: SpenAction,
    val dynamicCameraPackage: String,
    val dynamicRules: Map<String, DynamicRule>,
    val multiPressEnabled: Boolean,
) {
    fun action(gesture: Gesture): SpenAction =
        actions[gesture] ?: gesture.defaultAction

    fun packageName(gesture: Gesture): String =
        packages[gesture].orEmpty()

    fun url(gesture: Gesture): String =
        urls[gesture].orEmpty()
}

/**
 * AirCommand-process view of the module settings.
 *
 * The result is cached for one second so a double-tap and a single press in quick succession do
 * not each perform a binder call. A provider failure returns null, which makes every hook fall
 * back to stock behavior.
 */
object SettingsBridge {

    private const val TAG = "SpenMod"
    private const val CACHE_MS = 1_000L
    private const val RETRY_AFTER_MS = 10_000L

    private val URI = Uri.parse("content://${SpenSettings.AUTHORITY}/")

    @Volatile
    private var cached: SpenConfig? = null

    @Volatile
    private var loadedAt = 0L

    @Volatile
    private var failedAt = 0L

    fun config(context: Context): SpenConfig? {
        val now = SystemClock.elapsedRealtime()
        cached?.let { if (now - loadedAt < CACHE_MS) return it }
        if (failedAt != 0L && now - failedAt < RETRY_AFTER_MS) return null

        return try {
            val bundle = context.contentResolver.call(
                URI,
                SpenSettingsProvider.METHOD_GET_ALL,
                null,
                null,
            )
            if (bundle == null) {
                failedAt = now
                Log.w(TAG, "Settings provider returned no data; using stock behavior")
                return null
            }

            val actions = Gesture.entries.associateWith { gesture ->
                val action = SpenAction.fromId(
                    bundle.getString(SpenSettings.actionKey(gesture)),
                )
                if (action == SpenAction.STOCK && !gesture.supportsStock) {
                    SpenAction.NONE
                } else {
                    action
                }
            }
            val loaded = SpenConfig(
                enabled = bundle.getBoolean(SpenSettings.KEY_ENABLED, true),
                toastFeedback = bundle.getBoolean(SpenSettings.KEY_TOAST, true),
                actions = actions,
                packages = Gesture.entries.associateWith {
                    bundle.getString(SpenSettings.packageKey(it)).orEmpty()
                },
                urls = Gesture.entries.associateWith {
                    bundle.getString(SpenSettings.urlKey(it)).orEmpty()
                },
                dynamicFallback = SpenAction.fromId(
                    bundle.getString(SpenSettings.KEY_DYNAMIC_FALLBACK),
                ).takeIf { it != SpenAction.DYNAMIC } ?: SpenAction.STOCK,
                dynamicCameraPackage = bundle.getString(SpenSettings.KEY_DYNAMIC_CAMERA)
                    ?.takeIf { it.isNotBlank() }
                    ?: SpenSettings.DEFAULT_CAMERA_PACKAGE,
                dynamicRules = bundle
                    .getStringArrayList(SpenSettings.KEY_DYNAMIC_RULES)
                    .orEmpty()
                    .mapNotNull(DynamicRule::decode)
                    .associateBy { it.packageName },
                multiPressEnabled = bundle.getBoolean(SpenSettings.KEY_MULTI_PRESS, false),
            )
            cached = loaded
            loadedAt = now
            failedAt = 0L
            loaded
        } catch (t: Throwable) {
            failedAt = now
            Log.w(TAG, "Settings read failed: ${t.javaClass.simpleName}: ${t.message}")
            null
        }
    }
}
