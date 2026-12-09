package io.github.rushiranpise.spenmod.settings

import android.content.Context
import android.os.Bundle

/**
 * Module-side persistence. The AirCommand process never reads this file directly; it asks
 * [SpenSettingsProvider] for a small snapshot so the module's private storage stays private.
 */
object SpenSettings {

    const val AUTHORITY = "io.github.rushiranpise.spenmod.settings"
    const val PREFS_NAME = "spen_mod"

    const val KEY_ENABLED = "enabled"
    const val KEY_TOAST = "toast_feedback"
    const val KEY_DYNAMIC_FALLBACK = "dynamic_fallback"
    const val KEY_DYNAMIC_CAMERA = "dynamic_camera_package"
    const val KEY_DYNAMIC_RULES = "dynamic_rules"
    const val KEY_MULTI_PRESS = "multi_press_enabled"
    const val DEFAULT_CAMERA_PACKAGE = "com.sec.android.app.camera"

    fun actionKey(gesture: Gesture) = "${gesture.keyPrefix}_action"
    fun packageKey(gesture: Gesture) = "${gesture.keyPrefix}_package"
    fun urlKey(gesture: Gesture) = "${gesture.keyPrefix}_url"

    fun defaultAction(gesture: Gesture): SpenAction = gesture.defaultAction

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun toastFeedback(context: Context): Boolean =
        prefs(context).getBoolean(KEY_TOAST, true)

    fun setToastFeedback(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_TOAST, enabled).apply()
    }

    fun action(context: Context, gesture: Gesture): SpenAction =
        SpenAction.fromId(prefs(context).getString(actionKey(gesture), null))
            .takeIf { it != SpenAction.STOCK || defaultAction(gesture) == SpenAction.STOCK }
            ?: defaultAction(gesture)

    fun setAction(context: Context, gesture: Gesture, action: SpenAction) {
        prefs(context).edit().putString(actionKey(gesture), action.id).apply()
    }

    fun packageName(context: Context, gesture: Gesture): String =
        prefs(context).getString(packageKey(gesture), "").orEmpty()

    fun setPackageName(context: Context, gesture: Gesture, packageName: String) {
        prefs(context).edit().putString(packageKey(gesture), packageName.trim()).apply()
    }

    fun url(context: Context, gesture: Gesture): String =
        prefs(context).getString(urlKey(gesture), "").orEmpty()

    fun setUrl(context: Context, gesture: Gesture, url: String) {
        prefs(context).edit().putString(urlKey(gesture), url.trim()).apply()
    }

    /**
     * Action used by Dynamic when no rule, camera or playing media matches.
     *
     * STOCK means "let the gesture do what Samsung normally does"; it is the default so Dynamic
     * is harmless until the user configures a fallback.
     */
    fun dynamicFallback(context: Context): SpenAction =
        SpenAction.fromId(prefs(context).getString(KEY_DYNAMIC_FALLBACK, null))
            .takeIf { it != SpenAction.DYNAMIC }
            ?: SpenAction.STOCK

    fun setDynamicFallback(context: Context, action: SpenAction) {
        val stored = if (action == SpenAction.DYNAMIC) SpenAction.STOCK else action
        prefs(context).edit().putString(KEY_DYNAMIC_FALLBACK, stored.id).apply()
    }

    fun dynamicCameraPackage(context: Context): String =
        prefs(context).getString(KEY_DYNAMIC_CAMERA, DEFAULT_CAMERA_PACKAGE)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_CAMERA_PACKAGE

    fun setDynamicCameraPackage(context: Context, packageName: String) {
        prefs(context).edit().putString(KEY_DYNAMIC_CAMERA, packageName.trim()).apply()
    }

    fun dynamicRules(context: Context): List<DynamicRule> =
        prefs(context).getStringSet(KEY_DYNAMIC_RULES, emptySet()).orEmpty()
            .mapNotNull(DynamicRule::decode)
            .distinctBy { it.packageName }
            .sortedBy { it.packageName }

    fun setDynamicRule(
        context: Context,
        packageName: String,
        actions: Map<Gesture, SpenAction>,
    ) {
        val cleaned = actions
            .filterValues { it != SpenAction.DYNAMIC }
            .toMutableMap()
        // Count gestures have no stock behavior; normalize a stray STOCK to NONE.
        Gesture.pressCountGestures.forEach { gesture ->
            if (cleaned[gesture] == SpenAction.STOCK) cleaned[gesture] = SpenAction.NONE
        }
        if (cleaned.isEmpty()) {
            removeDynamicRule(context, packageName)
            return
        }
        val rules = dynamicRules(context)
            .filterNot { it.packageName == packageName } +
            DynamicRule(packageName, cleaned)
        prefs(context).edit()
            .putStringSet(KEY_DYNAMIC_RULES, rules.map { it.encode() }.toSet())
            .apply()
    }

    fun setDynamicRuleAction(
        context: Context,
        packageName: String,
        gesture: Gesture,
        action: SpenAction,
    ) {
        if (action == SpenAction.DYNAMIC) return
        val existing = dynamicRules(context).firstOrNull { it.packageName == packageName }
        val actions = existing?.actions.orEmpty().toMutableMap()
        actions[gesture] = action
        setDynamicRule(context, packageName, actions)
    }

    fun clearDynamicRuleAction(context: Context, packageName: String, gesture: Gesture) {
        val existing = dynamicRules(context).firstOrNull { it.packageName == packageName }
            ?: return
        val actions = existing.actions.toMutableMap()
        actions.remove(gesture)
        setDynamicRule(context, packageName, actions)
    }

    fun removeDynamicRule(context: Context, packageName: String) {
        val rules = dynamicRules(context).filterNot { it.packageName == packageName }
        prefs(context).edit()
            .putStringSet(KEY_DYNAMIC_RULES, rules.map { it.encode() }.toSet())
            .apply()
    }

    /**
     * True when any press-count gesture above one has an action other than **Do nothing**.
     * Multi-press detection delays the single-press action, so it stays off until the user
     * actually gives one of those gestures something to do. A rule alone cannot enable it,
     * because rules are only consulted when the global action for that gesture is Dynamic.
     */
    fun multiPressEnabled(context: Context): Boolean =
        Gesture.pressCountGestures.any { gesture ->
            val count = gesture.pressCount ?: return@any false
            count >= 2 && action(context, gesture) != SpenAction.NONE
        }

    fun bundle(context: Context): Bundle = Bundle().apply {
        putBoolean(KEY_ENABLED, isEnabled(context))
        putBoolean(KEY_TOAST, toastFeedback(context))
        putBoolean(KEY_MULTI_PRESS, multiPressEnabled(context))
        putString(KEY_DYNAMIC_FALLBACK, dynamicFallback(context).id)
        putString(KEY_DYNAMIC_CAMERA, dynamicCameraPackage(context))
        putStringArrayList(
            KEY_DYNAMIC_RULES,
            ArrayList(dynamicRules(context).map { it.encode() }),
        )
        Gesture.entries.forEach { gesture ->
            putString(actionKey(gesture), action(context, gesture).id)
            putString(packageKey(gesture), packageName(context, gesture))
            putString(urlKey(gesture), url(context, gesture))
        }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
