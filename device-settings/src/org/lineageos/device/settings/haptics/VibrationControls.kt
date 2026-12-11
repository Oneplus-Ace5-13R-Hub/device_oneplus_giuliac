/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.haptics

import android.content.Context
import android.os.SystemProperties
import android.provider.Settings

/** Stock vibration controls this page can actually change. */
object VibrationControls {
    const val FINGERPRINT = "persist.sys.fingerprint_vibration"
    private const val OFF = 0
    private const val DEFAULT = 2

    data class Level(val key: String, val title: Int)

    fun level(context: Context, key: String): Int {
        val value = Settings.System.getInt(context.contentResolver, key, DEFAULT)
        return if (value < OFF) DEFAULT else value.coerceIn(OFF, 3)
    }

    fun setLevel(context: Context, key: String, value: Int) {
        Settings.System.putInt(context.contentResolver, key, value.coerceIn(OFF, 3))
    }

    fun enabled(context: Context, key: String, default: Boolean = true): Boolean =
        Settings.System.getInt(context.contentResolver, key, if (default) 1 else 0) == 1

    fun setEnabled(context: Context, key: String, enabled: Boolean) {
        Settings.System.putInt(context.contentResolver, key, if (enabled) 1 else 0)
    }

    fun secureEnabled(context: Context, key: String, default: Boolean = false): Boolean =
        Settings.Secure.getInt(context.contentResolver, key, if (default) 1 else 0) == 1

    fun setSecureEnabled(context: Context, key: String, enabled: Boolean) {
        Settings.Secure.putInt(context.contentResolver, key, if (enabled) 1 else 0)
    }

    fun fingerprint(): Boolean = SystemProperties.getBoolean(FINGERPRINT, true)

    fun setFingerprint(enabled: Boolean) {
        SystemProperties.set(FINGERPRINT, if (enabled) "1" else "0")
    }
}
