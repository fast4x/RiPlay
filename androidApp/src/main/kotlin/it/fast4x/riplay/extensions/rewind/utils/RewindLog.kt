package it.fast4x.riplay.extensions.rewind.utils

import android.util.Log
import timber.log.Timber

/**
 * The rewind problems must be visible also in the release builds, where Timber
 * may not be planted: everything is written to logcat with the "RiPlayRewind" tag
 * so a user report can be diagnosed with a simple logcat.
 */
internal object RewindLog {
    private const val TAG = "RiPlayRewind"

    fun d(message: String) {
        Timber.d(message)
        Log.d(TAG, message)
    }

    fun w(message: String) {
        Timber.w(message)
        Log.w(TAG, message)
    }

    fun e(message: String, throwable: Throwable? = null) {
        Timber.e(throwable, message)
        Log.e(TAG, message, throwable)
    }
}
