/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.haptics

import android.content.Context
import android.provider.Settings
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import org.lineageos.device.settings.R
import java.io.FileWriter

class HapticStyle(val value: String, val title: Int, val tag: Int, val id: Int, val waves: Map<String, HapticWave>)

object HapticProfile {
    private const val SETTINGS_TOUCH_STYLE = "touch_style_vibration_intensity"
    private const val PROC_TOUCH_STYLE = "/proc/vibrator/touch_style"

    const val STYLE_CRISP = "def_style"
    const val STYLE_SOFT = "soft_style"

    val STYLES = listOf(
        HapticStyle(STYLE_CRISP, R.string.haptics_crisp, R.string.haptics_crisp_summary, 0, HapticWaves.OP15_CRISP),
        HapticStyle(STYLE_SOFT, R.string.haptics_gentle, R.string.haptics_gentle_summary, 1, HapticWaves.OP15_GENTLE),
    )

    fun get(): String {
        return STYLE_CRISP
    }

    fun set(context: Context, style: String) {
        val id = if (style == STYLE_SOFT) 1 else 0
        try {
            Settings.System.putInt(context.contentResolver, SETTINGS_TOUCH_STYLE, id)
            FileWriter(PROC_TOUCH_STYLE).use { it.write(id.toString()) }
        } catch (e: Exception) {
            // ignore
        }
    }

    fun style(profile: String): HapticStyle = STYLES.firstOrNull { it.value == profile } ?: STYLES.first()

    fun play(context: Context, effectId: Int) {
        val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        vibrator.vibrate(
            VibrationEffect.createPredefined(effectId),
            VibrationAttributes.createForUsage(VibrationAttributes.USAGE_HARDWARE_FEEDBACK),
        )
    }
}
