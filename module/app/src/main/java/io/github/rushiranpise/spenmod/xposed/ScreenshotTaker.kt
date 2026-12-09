package io.github.rushiranpise.spenmod.xposed

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Best-effort screenshot action.
 *
 * AirCommand holds READ_FRAME_BUFFER, so the platform screencap binary can capture the display
 * under AirCommand's UID. The PNG is copied into MediaStore; if MediaStore is unavailable, it is
 * written to the app's external Pictures directory and the toast reports that.
 */
object ScreenshotTaker {

    private const val TAG = "SpenMod"

    fun captureAsync(context: Context, toastFeedback: Boolean) {
        val app = context.applicationContext ?: context
        Thread {
            val message = capture(app)
            ActionExecutor.toast(app, message, toastFeedback)
        }.start()
    }

    private fun capture(context: Context): String {
        val temp = File(context.cacheDir, "spenmod_${System.currentTimeMillis()}.png")
        var process: Process? = null
        return try {
            val running = ProcessBuilder("/system/bin/screencap", "-p", temp.absolutePath)
                .redirectErrorStream(true)
                .start()
            process = running
            val finished = running.waitFor(5, TimeUnit.SECONDS)
            if (!finished) {
                running.destroyForcibly()
                return "Screenshot timed out"
            }
            if (running.exitValue() != 0 || !temp.exists() || temp.length() == 0L) {
                return "Screenshot failed"
            }

            val bitmap = BitmapFactory.decodeFile(temp.absolutePath)
                ?: return "Screenshot failed"
            try {
                if (saveToMediaStore(context, bitmap)) {
                    "Screenshot saved"
                } else {
                    saveToAppStorage(context, temp)
                }
            } finally {
                bitmap.recycle()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Screenshot failed: ${t.javaClass.simpleName}: ${t.message}")
            "Screenshot failed"
        } finally {
            process?.destroy()
            temp.delete()
        }
    }

    private fun saveToMediaStore(context: Context, bitmap: Bitmap): Boolean {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "Screenshot_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/Screenshots",
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return false
        return try {
            val stream = resolver.openOutputStream(uri) ?: return false
            val written = stream.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (!written) {
                resolver.delete(uri, null, null)
                return false
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "MediaStore screenshot failed: ${t.javaClass.simpleName}: ${t.message}")
            try {
                resolver.delete(uri, null, null)
            } catch (_: Throwable) {
            }
            false
        }
    }

    private fun saveToAppStorage(context: Context, source: File): String {
        val directory = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
            ?: return "Screenshot failed"
        return try {
            val target = File(directory, source.name)
            source.copyTo(target, overwrite = true)
            "Screenshot saved to ${target.parentFile?.name ?: "app storage"}"
        } catch (t: Throwable) {
            Log.w(TAG, "Fallback screenshot save failed: ${t.javaClass.simpleName}")
            "Screenshot failed"
        }
    }
}
