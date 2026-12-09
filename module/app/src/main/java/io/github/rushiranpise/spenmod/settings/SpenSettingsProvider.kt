package io.github.rushiranpise.spenmod.settings

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Process
import android.util.Log

/**
 * Read-only configuration bridge plus the one privileged action that cannot run in AirCommand:
 * toggling the flashlight, which needs the module app's CAMERA permission.
 */
class SpenSettingsProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        context?.let { TorchController.initialize(it) }
        return true
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val context = context ?: return null
        return when (method) {
            METHOD_GET_ALL -> {
                if (!isTrustedReader(context)) {
                    Log.w(TAG, "Rejected settings read from uid ${Binder.getCallingUid()}")
                    null
                } else {
                    SpenSettings.bundle(context)
                }
            }

            METHOD_TOGGLE_TORCH -> {
                if (!isTrustedCaller(context)) {
                    Log.w(TAG, "Rejected torch toggle from uid ${Binder.getCallingUid()}")
                    Bundle().apply {
                        putBoolean(EXTRA_OK, false)
                        putString(EXTRA_ERROR, "caller")
                    }
                } else {
                    TorchController.toggle(context)
                }
            }

            METHOD_TORCH_STATE -> {
                if (!isTrustedCaller(context)) null else TorchController.state(context)
            }

            else -> null
        }
    }

    private fun isTrustedReader(context: Context): Boolean {
        val uid = Binder.getCallingUid()
        if (uid == Process.myUid()) return true
        return isAirCommandUid(context, uid)
    }

    private fun isTrustedCaller(context: Context): Boolean {
        val uid = Binder.getCallingUid()
        if (uid == Process.myUid()) return true
        return isAirCommandUid(context, uid)
    }

    private fun isAirCommandUid(context: Context, uid: Int): Boolean = try {
        uid == context.packageManager.getPackageUid(AIRCOMMAND_PACKAGE, 0)
    } catch (t: Throwable) {
        Log.w(TAG, "AirCommand UID lookup failed: ${t.javaClass.simpleName}")
        false
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    companion object {
        const val METHOD_GET_ALL = "get_all"
        const val METHOD_TOGGLE_TORCH = "toggle_torch"
        const val METHOD_TORCH_STATE = "torch_state"

        const val EXTRA_OK = "ok"
        const val EXTRA_ON = "on"
        const val EXTRA_ERROR = "error"

        private const val AIRCOMMAND_PACKAGE = "com.samsung.android.service.aircommand"
        private const val TAG = "SpenMod"
    }
}
