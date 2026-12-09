package io.github.rushiranpise.spenmod.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log

/**
 * Torch control lives in the module app process, because AirCommand does not hold CAMERA.
 * The hook calls the exported provider; this object runs with the module app's permissions.
 */
object TorchController {

    private const val TAG = "SpenMod"
    private var cameraId: String? = null
    private var torchOn = false
    private var callbackRegistered = false

    fun initialize(context: Context) {
        val manager = context.getSystemService(CameraManager::class.java) ?: return
        cameraId = findFlashCamera(manager)
        if (callbackRegistered) return

        try {
            manager.registerTorchCallback(
                object : CameraManager.TorchCallback() {
                    override fun onTorchModeChanged(id: String, enabled: Boolean) {
                        if (id == cameraId) torchOn = enabled
                    }

                    override fun onTorchModeUnavailable(id: String) {
                        if (id == cameraId) torchOn = false
                    }
                },
                Handler(Looper.getMainLooper()),
            )
            callbackRegistered = true
        } catch (t: Throwable) {
            // Camera permission may not be granted yet. Toggling still works after the user grants it.
            Log.i(TAG, "Torch callback not registered yet: ${t.javaClass.simpleName}")
        }
    }

    fun toggle(context: Context): Bundle {
        if (context.checkSelfPermission(Manifest.permission.CAMERA) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return result(ok = false, error = "permission")
        }

        // Retry initialization after the user grants CAMERA; it was skipped on first provider use.
        initialize(context)

        val manager = context.getSystemService(CameraManager::class.java)
            ?: return result(ok = false, error = "camera_manager")
        val id = cameraId ?: findFlashCamera(manager)?.also { cameraId = it }
            ?: return result(ok = false, error = "no_flash")

        return try {
            val desired = !torchOn
            manager.setTorchMode(id, desired)
            torchOn = desired
            result(ok = true, on = desired)
        } catch (t: Throwable) {
            Log.w(TAG, "Torch toggle failed: ${t.javaClass.simpleName}: ${t.message}")
            result(ok = false, error = "failed")
        }
    }

    fun state(context: Context): Bundle = Bundle().apply {
        putBoolean(SpenSettingsProvider.EXTRA_OK, true)
        putBoolean(SpenSettingsProvider.EXTRA_ON, torchOn)
        putBoolean(
            "permission",
            context.checkSelfPermission(Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    private fun findFlashCamera(manager: CameraManager): String? = try {
        manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    } catch (t: Throwable) {
        Log.w(TAG, "Flash camera lookup failed: ${t.javaClass.simpleName}: ${t.message}")
        null
    }

    private fun result(ok: Boolean, on: Boolean = false, error: String? = null): Bundle =
        Bundle().apply {
            putBoolean(SpenSettingsProvider.EXTRA_OK, ok)
            putBoolean(SpenSettingsProvider.EXTRA_ON, on)
            if (error != null) putString(SpenSettingsProvider.EXTRA_ERROR, error)
        }
}
