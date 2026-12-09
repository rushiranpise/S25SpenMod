package io.github.rushiranpise.spenmod

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage
import io.github.rushiranpise.spenmod.xposed.AirCommandHook

/**
 * Legacy Xposed API entry point, declared in assets/xposed_init.
 *
 * AirCommand gets the action hooks. Everything is wrapped so a failure falls back to stock
 * behavior.
 */
class SpenModHook : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            when (lpparam.packageName) {
                AirCommandHook.PACKAGE -> {
                    AirCommandHook.install(lpparam.classLoader)
                    XposedBridge.log("SpenMod: AirCommand hooks installed in ${lpparam.processName}")
                }
            }
        } catch (t: Throwable) {
            XposedBridge.log("SpenMod: hook install failed in ${lpparam.packageName}: ${t.stackTraceToString()}")
        }
    }
}
