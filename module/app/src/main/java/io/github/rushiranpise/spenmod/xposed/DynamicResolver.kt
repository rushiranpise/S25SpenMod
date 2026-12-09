package io.github.rushiranpise.spenmod.xposed

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.util.Log
import io.github.rushiranpise.spenmod.settings.Gesture
import io.github.rushiranpise.spenmod.settings.SpenAction
import io.github.rushiranpise.spenmod.settings.SpenConfig

/**
 * Resolves the Dynamic action at press time inside AirCommand's privileged process.
 *
 * Priority:
 *  1. An explicit per-app rule for this gesture (the user's intent always wins).
 *  2. The configured camera app in the foreground -> camera shutter.
 *  3. A media session that is actually playing -> play/pause.
 *  4. The user's fallback action.
 *
 * AirCommand already holds REAL_GET_TASKS, MANAGE_ACTIVITY_TASKS and MEDIA_CONTENT_CONTROL, so
 * these checks run without any extra permission. Nothing here blocks; on any failure the
 * resolver falls through to the next check and ultimately to the fallback action.
 */
object DynamicResolver {

    private const val TAG = "SpenMod"

    data class Decision(
        val action: SpenAction,
        val packageName: String,
        val url: String,
    )

    fun resolve(
        context: Context,
        config: SpenConfig,
        gesture: Gesture,
        fallbackPackage: String,
        fallbackUrl: String,
    ): Decision {
        val foreground = foregroundPackage(context)
        if (foreground != null) {
            val ruleAction = config.dynamicRules[foreground]?.action(gesture)
            if (ruleAction != null) {
                Log.i(
                    TAG,
                    "Dynamic: rule $foreground ${gesture.keyPrefix} -> ${ruleAction.id}",
                )
                return Decision(ruleAction, fallbackPackage, fallbackUrl)
            }
            if (foreground == config.dynamicCameraPackage) {
                Log.i(TAG, "Dynamic: camera in foreground -> shutter")
                return Decision(SpenAction.CAMERA_SHUTTER, "", "")
            }
        }

        if (mediaPlaying(context)) {
            Log.i(TAG, "Dynamic: media playing -> play/pause")
            return Decision(SpenAction.PLAY_PAUSE, "", "")
        }

        Log.i(TAG, "Dynamic: fallback -> ${config.dynamicFallback.id}")
        return Decision(config.dynamicFallback, fallbackPackage, fallbackUrl)
    }

    private fun foregroundPackage(context: Context): String? {
        try {
            val activityManager =
                context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            @Suppress("DEPRECATION")
            val top = activityManager?.getRunningTasks(1)?.firstOrNull()?.topActivity
            top?.packageName?.takeIf { it.isNotBlank() }?.let { return it }
        } catch (t: Throwable) {
            Log.w(TAG, "Dynamic: getRunningTasks failed: ${t.javaClass.simpleName}")
        }
        return foregroundFromTaskManager()
    }

    /**
     * Second path for builds where the deprecated [ActivityManager.getRunningTasks] call is
     * restricted. AirCommand holds MANAGE_ACTIVITY_TASKS, so the hidden task-manager call works.
     */
    private fun foregroundFromTaskManager(): String? = try {
        val clazz = Class.forName("android.app.ActivityTaskManager")
        val service = clazz.getMethod("getService").invoke(null)
        val getTasks = clazz.methods.firstOrNull {
            it.name == "getTasks" &&
                it.parameterTypes.isNotEmpty() &&
                it.parameterTypes[0] == Int::class.javaPrimitiveType
        }
        if (service == null || getTasks == null) {
            null
        } else {
            val args = arrayOfNulls<Any?>(getTasks.parameterTypes.size)
            args[0] = 1
            for (index in 1 until args.size) {
                args[index] = when (getTasks.parameterTypes[index]) {
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    else -> null
                }
            }
            val tasks = getTasks.invoke(service, *args) as? List<*>
            val top = tasks?.firstOrNull()
            val component = top?.javaClass?.fields
                ?.firstOrNull { it.name == "topActivity" }
                ?.get(top) as? ComponentName
            component?.packageName
        }
    } catch (t: Throwable) {
        Log.w(TAG, "Dynamic: ActivityTaskManager failed: ${t.javaClass.simpleName}")
        null
    }

    private fun mediaPlaying(context: Context): Boolean {
        try {
            val manager =
                context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            if (manager != null) {
                val sessions = manager.getActiveSessions(null)
                if (sessions.isNotEmpty()) {
                    return sessions.any { session ->
                        when (session.playbackState?.state) {
                            PlaybackState.STATE_PLAYING,
                            PlaybackState.STATE_BUFFERING,
                            -> true

                            else -> false
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(
                TAG,
                "Dynamic: media-session check failed: ${t.javaClass.simpleName}: ${t.message}",
            )
        }

        // Fallback for devices or sessions that do not expose playback state to this process.
        return try {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            audio?.isMusicActive == true
        } catch (t: Throwable) {
            false
        }
    }
}
