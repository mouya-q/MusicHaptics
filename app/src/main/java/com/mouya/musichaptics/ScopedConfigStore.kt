package com.mouya.musichaptics

import android.util.Base64

/** Names the process-level preference store without relying on delimiter parsing. */
object ScopedConfigStore {
    private const val PROCESS_PREFIX = "scoped_haptics_process_"

    fun processPrefsName(packageName: String, processName: String): String {
        val identity = "$packageName\u0000$processName"
        val encoded = Base64.encodeToString(
            identity.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return PROCESS_PREFIX + encoded
    }
}