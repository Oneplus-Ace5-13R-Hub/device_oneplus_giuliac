/*
 * Copyright (C) 2018-2024 crDroid Android Project
 * Copyright (C) 2025 AlphaDroid
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.lineageos.device.settings.ui.screens

import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.axion.compose.preferences.BasePreference
import com.android.axion.compose.preferences.ClickablePreference
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.SwitchPreference
import org.lineageos.device.settings.Constants
import org.lineageos.device.settings.R
import org.lineageos.device.settings.display.AodBrightnessController
import org.lineageos.device.settings.display.DisplayModeController
import org.lineageos.device.settings.display.HbmController
import org.lineageos.device.settings.display.LowPowerAodController
import org.lineageos.device.settings.display.PwmController
import org.lineageos.device.settings.display.SunlightBoostController
import org.lineageos.device.settings.audio.AudioxController
import org.lineageos.device.settings.battery.BatteryHealth
import org.lineageos.device.settings.fastcharge.FastChargeController
import org.lineageos.device.settings.haptics.HapticProfile
import org.lineageos.device.settings.refreshrate.RefreshRateController
import org.lineageos.device.settings.ui.LocalPanelRate
import org.lineageos.device.settings.ui.OnResume
import org.lineageos.device.settings.ui.PrefIcon
import org.lineageos.device.settings.ui.defaultPrefs
import org.lineageos.device.settings.ui.picker.HbmWarningDialog
import org.lineageos.device.settings.ui.SettingsScroll
import org.lineageos.device.settings.utils.FileUtils

private const val TAG = "DeviceSettings"
private const val KEY_SHOW_HBM_WARNING = "hbm_warning"

@Composable
fun MainScreen(
    contentPadding: PaddingValues,
    onOpenBypass: () -> Unit,
    onOpenBatteryHealth: () -> Unit,
    onOpenRefresh: () -> Unit,
    onOpenGameBar: () -> Unit,
    onOpenHaptics: () -> Unit,
    onOpenSoundEffects: () -> Unit,
    onOpenSpeakerCleaner: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { defaultPrefs(context) }
    val display = remember { DisplayModeController.getInstance(context) }
    val hbmController = remember { HbmController.getInstance(context) }
    val pwmController = remember { PwmController.getInstance(context) }
    val aodController = remember { AodBrightnessController.getInstance(context) }
    val lowPowerAod = remember { LowPowerAodController.getInstance(context) }
    val fastCharge = remember { FastChargeController.getInstance(context) }
    val sunlightBoost = remember { SunlightBoostController.getInstance(context) }
    val refreshRate = remember { RefreshRateController.getInstance(context) }
    val panel = LocalPanelRate.current
    val cr = context.contentResolver

    val pwmSupported = remember { pwmController.isPwmSupported }
    val hbmWritable = FileUtils.isFileWritable(Constants.NODE_HBM)
    val aodPresent = FileUtils.isFileWritable(Constants.NODE_AOD_LIGHT_MODE)
    val fastSupported = fastCharge.isSupported

    var pwm by remember { mutableStateOf(pwmController.isPwmEnabled) }
    var hbm by remember { mutableStateOf(hbmController.isHbmEnabled) }
    var sunlight by remember {
        mutableStateOf(prefs.getBoolean(Constants.KEY_SUNLIGHT_BOOST, true))
    }
    var aodHigh by remember { mutableStateOf(aodController.isHighBrightnessEnabled) }
    val lowPowerSupported = remember { lowPowerAod.isSupported }
    var aodLowPower by remember { mutableStateOf(lowPowerAod.isEnabled) }
    var fastOn by remember { mutableStateOf(fastCharge.isFastChargingEnabled) }
    var nightOn by remember { mutableStateOf(fastCharge.isNightModeEnabled) }
    var showHbmWarning by remember { mutableStateOf(false) }
    var ltpoFloor by remember { mutableIntStateOf(refreshRate.ltpoFloor) }
    var hapticProfile by remember { mutableStateOf(HapticProfile.get()) }
    val batterySupported = remember { BatteryHealth.supported }
    var batteryInfo by remember { mutableStateOf(BatteryHealth.read()) }
    val audiox = remember { AudioxController.getInstance(context) }
    val audioxState = audiox.state.collectAsState().value

    fun syncHbmPwm() {
        var pwmEnabled = pwmController.isPwmEnabled
        var hbmEnabled = hbmController.isHbmEnabled
        if (pwmEnabled && hbmEnabled) {
            Log.i(TAG, "PWM is enabled, disabling HBM (PWM has priority)")
            hbmController.disableHbm()
            display.broadcastStateChange()
            hbmEnabled = false
        }
        pwm = pwmEnabled
        hbm = hbmEnabled
    }

    OnResume {
        syncHbmPwm()
        sunlight = prefs.getBoolean(Constants.KEY_SUNLIGHT_BOOST, true)
        if (fastSupported) {
            fastOn = fastCharge.isFastChargingEnabled
            nightOn = fastCharge.isNightModeEnabled
        }
        aodHigh = aodController.isHighBrightnessEnabled
        aodLowPower = lowPowerAod.isEnabled
        ltpoFloor = refreshRate.ltpoFloor
        hapticProfile = HapticProfile.get()
        batteryInfo = BatteryHealth.read()
    }

    SettingsScroll(contentPadding) {

        PreferenceGroup(title = stringResource(R.string.display_category_title)) {
            item {
                BasePreference(
                    title = stringResource(R.string.refresh_rate_ltpo_title),
                    summary = if (hbm) {
                        stringResource(R.string.refresh_rate_locked_hbm)
                    } else {
                        ltpoFloorSummary(context, ltpoFloor)
                    },
                    customIcon = { PrefIcon(R.drawable.ic_ltpo) },
                    modifier = Modifier.clickable(onClick = onOpenRefresh),
                    widget = { LiveRateChip(panel.hz) },
                )
            }
            if (pwmSupported) {
                item {
                    SwitchPreference(
                        title = stringResource(R.string.onepulse_pwm_mode_title),
                        summary = stringResource(R.string.onepulse_pwm_mode_summary),
                        checked = pwm,
                        customIcon = { PrefIcon(R.drawable.ic_pwm) },
                        onCheckedChange = { enable ->
                            if (enable) {
                                if (!display.enablePwm()) return@SwitchPreference
                                Log.i(TAG, "PWM enabled")
                                pwm = true
                                hbm = false
                            } else {
                                if (!display.disablePwm()) return@SwitchPreference
                                Log.i(TAG, "PWM disabled")
                                pwm = false
                            }
                        },
                    )
                }
            }
            item {
                SwitchPreference(
                    title = stringResource(R.string.hbm_title),
                    summary = stringResource(R.string.hbm_summary),
                    checked = hbm,
                    enabled = hbmWritable && !pwm,
                    customIcon = { PrefIcon(R.drawable.ic_hbm) },
                    onCheckedChange = { enable ->
                        if (enable && pwmController.isPwmEnabled) {
                            Log.i(TAG, "Cannot enable HBM while PWM is active")
                            return@SwitchPreference
                        }
                        if (enable && prefs.getBoolean(KEY_SHOW_HBM_WARNING, true)) {
                            showHbmWarning = true
                            return@SwitchPreference
                        }
                        if (enable) {
                            if (!display.enableHbm()) return@SwitchPreference
                            Log.i(TAG, "HBM enabled")
                            hbm = true
                        } else {
                            if (!display.disableHbm()) return@SwitchPreference
                            Log.i(TAG, "HBM disabled")
                            hbm = false
                        }
                    },
                )
            }
            item {
                SwitchPreference(
                    title = stringResource(R.string.sunlight_boost_title),
                    summary = stringResource(R.string.sunlight_boost_summary),
                    checked = sunlight,
                    enabled = hbmWritable,
                    customIcon = { PrefIcon(R.drawable.ic_hbm) },
                    onCheckedChange = { enable ->
                        prefs.edit().putBoolean(Constants.KEY_SUNLIGHT_BOOST, enable).commit()
                        sunlightBoost.updateState()
                        sunlight = enable
                    },
                )
            }
            if (aodPresent) {
                item {
                    SwitchPreference(
                        title = stringResource(R.string.aod_high_brightness_title),
                        summary = stringResource(R.string.aod_high_brightness_summary),
                        checked = aodHigh,
                        customIcon = { PrefIcon(R.drawable.ic_aod_brightness) },
                        onCheckedChange = { high ->
                            if (!aodController.setHighBrightness(high)) {
                                Log.w(TAG, "Failed to set AOD high brightness=$high")
                            }
                            aodHigh = high
                        },
                    )
                }
            }
            if (lowPowerSupported) {
                item {
                    SwitchPreference(
                        title = stringResource(R.string.aod_low_power_title),
                        summary = stringResource(R.string.aod_low_power_summary),
                        checked = aodLowPower,
                        customIcon = { PrefIcon(R.drawable.ic_aod_brightness) },
                        onCheckedChange = { enable ->
                            if (!lowPowerAod.setEnabled(enable)) {
                                Log.w(TAG, "Failed to set low-power AOD=$enable")
                            }
                            aodLowPower = enable
                        },
                    )
                }
            }
        }

        PreferenceGroup(title = stringResource(R.string.sound_haptics_category_title)) {
            if (audiox.available) {
                item {
                    ClickablePreference(
                        title = stringResource(R.string.sound_effects_title),
                        summary = stringResource(audioxState.mode.title),
                        customIcon = { PrefIcon(R.drawable.ic_sound_effects) },
                        onClick = onOpenSoundEffects,
                    )
                }
            }
            item {
                ClickablePreference(
                    title = stringResource(R.string.haptics_title),
                    summary = stringResource(HapticProfile.style(hapticProfile).title),
                    customIcon = { PrefIcon(R.drawable.ic_haptics) },
                    onClick = onOpenHaptics,
                )
            }
            item {
                ClickablePreference(
                    title = stringResource(R.string.speaker_cleaner_title),
                    summary = stringResource(R.string.speaker_cleaner_summary),
                    customIcon = { PrefIcon(R.drawable.ic_speaker_cleaner) },
                    onClick = onOpenSpeakerCleaner,
                )
            }
        }

        PreferenceGroup(title = stringResource(R.string.battery_category_title)) {
            if (batterySupported) {
                item {
                    ClickablePreference(
                        title = stringResource(R.string.battery_health_title),
                        summary = batteryHealthSummary(batteryInfo),
                        customIcon = { PrefIcon(R.drawable.ic_battery_health) },
                        onClick = onOpenBatteryHealth,
                    )
                }
            }
            item {
                ClickablePreference(
                    title = stringResource(R.string.bypass_charging_title),
                    summary = stringResource(R.string.bypass_charging_summary),
                    customIcon = { PrefIcon(R.drawable.ic_bypass_charging) },
                    onClick = onOpenBypass,
                )
            }
            item {
                SwitchPreference(
                    title = stringResource(R.string.fast_charging_title),
                    summary = stringResource(R.string.fast_charging_summary),
                    checked = fastOn,
                    enabled = fastSupported,
                    customIcon = { PrefIcon(R.drawable.ic_fast_charging) },
                    onCheckedChange = { enable ->
                        if (enable) {
                            fastCharge.setNightModeEnabled(false)
                            nightOn = false
                        }
                        fastCharge.setFastChargingEnabled(enable)
                        fastOn = enable
                        Log.i(
                            TAG,
                            "Fast charging " + if (enable) "enabled" else "disabled",
                        )
                    },
                )
            }
            item {
                SwitchPreference(
                    title = stringResource(R.string.night_charging_title),
                    summary = stringResource(R.string.night_charging_summary),
                    checked = nightOn,
                    enabled = fastSupported,
                    customIcon = { PrefIcon(R.drawable.ic_night_charging) },
                    onCheckedChange = { enable ->
                        if (enable) {
                            fastCharge.setFastChargingEnabled(false)
                            fastOn = false
                        }
                        fastCharge.setNightModeEnabled(enable)
                        nightOn = enable
                        Log.i(
                            TAG,
                            "Night charging " + if (enable) "enabled" else "disabled",
                        )
                    },
                )
            }
        }

        PreferenceGroup(title = stringResource(R.string.gaming_category_title)) {
            item {
                ClickablePreference(
                    title = stringResource(R.string.refresh_rate_app_title),
                    summary = stringResource(R.string.refresh_rate_app_summary),
                    customIcon = { PrefIcon(R.drawable.ic_refresh_rate) },
                    onClick = onOpenRefresh,
                )
            }
            item {
                ClickablePreference(
                    title = stringResource(R.string.game_bar_title),
                    summary = stringResource(R.string.game_bar_summary),
                    customIcon = { PrefIcon(R.drawable.ic_game_bar) },
                    onClick = onOpenGameBar,
                )
            }
        }
    }

    if (showHbmWarning) {
        HbmWarningDialog(
            onEnable = { dontShowAgain ->
                if (dontShowAgain) {
                    prefs.edit().putBoolean(KEY_SHOW_HBM_WARNING, false).apply()
                }
                if (display.enableHbm()) {
                    hbm = true
                    Log.i(TAG, "HBM enabled via dialog")
                } else {
                    Log.w(TAG, "Failed to enable HBM via dialog")
                }
                showHbmWarning = false
            },
            onCancel = { showHbmWarning = false },
        )
    }
}
