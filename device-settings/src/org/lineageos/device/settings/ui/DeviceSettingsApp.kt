/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import org.lineageos.device.settings.ui.screens.BatteryHealthScreen
import org.lineageos.device.settings.ui.screens.BypassChargingScreen
import org.lineageos.device.settings.ui.screens.GameBarSettingsScreen
import org.lineageos.device.settings.ui.screens.HapticsScreen
import org.lineageos.device.settings.ui.screens.MainScreen
import org.lineageos.device.settings.ui.screens.RefreshRateScreen
import org.lineageos.device.settings.ui.screens.SoundEffectsScreen
import org.lineageos.device.settings.ui.screens.SpeakerCleanerScreen

private val PageIn = fadeIn(tween(200))
private val PageOut = fadeOut(tween(160))

enum class DeviceSettingsDest(val route: String) {
    Main("main"),
    Bypass("bypass"),
    Refresh("refresh"),
    GameBar("gamebar"),
    Haptics("haptics"),
    SoundEffects("sound_effects"),
    BatteryHealth("battery_health"),
    SpeakerCleaner("speaker_cleaner"),
}

@Composable
fun DeviceSettingsApp(
    start: DeviceSettingsDest,
    onFinish: () -> Unit,
) {
    val navController = rememberNavController()
    val panelRate = rememberPanelRate()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: start.route
    val isAureONX = currentRoute == DeviceSettingsDest.SoundEffects.route
    BackHandler {
        if (!navController.popBackStack()) onFinish()
    }
    CompositionLocalProvider(LocalPanelRate provides panelRate) {
        DeviceSettingsScaffold(
            onBack = {
                if (!navController.popBackStack()) onFinish()
            },
            isAureONX = isAureONX,
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = start.route,
                modifier = Modifier.fillMaxSize(),
                // The banner stays put. A 700ms crossfade, or predictive back scaling
                // the list to 70% under that banner, reads as the page falling apart.
                enterTransition = { PageIn },
                exitTransition = { PageOut },
                popEnterTransition = { PageIn },
                popExitTransition = { PageOut },
                predictivePopEnterTransition = { _ -> PageIn },
                predictivePopExitTransition = { _ -> PageOut },
            ) {
                composable(DeviceSettingsDest.Main.route) {
                    MainScreen(
                        contentPadding = padding,
                        onOpenBypass = { navController.navigate(DeviceSettingsDest.Bypass.route) },
                        onOpenBatteryHealth = {
                            navController.navigate(DeviceSettingsDest.BatteryHealth.route)
                        },
                        onOpenRefresh = { navController.navigate(DeviceSettingsDest.Refresh.route) },
                        onOpenGameBar = { navController.navigate(DeviceSettingsDest.GameBar.route) },
                        onOpenHaptics = { navController.navigate(DeviceSettingsDest.Haptics.route) },
                        onOpenSoundEffects = {
                            navController.navigate(DeviceSettingsDest.SoundEffects.route)
                        },
                        onOpenSpeakerCleaner = {
                            navController.navigate(DeviceSettingsDest.SpeakerCleaner.route)
                        },
                    )
                }
                composable(DeviceSettingsDest.Bypass.route) {
                    BypassChargingScreen(contentPadding = padding)
                }
                composable(DeviceSettingsDest.BatteryHealth.route) {
                    BatteryHealthScreen(contentPadding = padding)
                }
                composable(DeviceSettingsDest.Refresh.route) {
                    RefreshRateScreen(contentPadding = padding)
                }
                composable(DeviceSettingsDest.GameBar.route) {
                    GameBarSettingsScreen(contentPadding = padding)
                }
                composable(DeviceSettingsDest.Haptics.route) {
                    HapticsScreen(contentPadding = padding)
                }
                composable(DeviceSettingsDest.SoundEffects.route) {
                    SoundEffectsScreen(contentPadding = padding)
                }
                composable(DeviceSettingsDest.SpeakerCleaner.route) {
                    SpeakerCleanerScreen(contentPadding = padding)
                }
            }
        }
    }
}
