/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui

import android.hardware.display.DisplayManager
import android.view.Display
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.lineageos.device.settings.Constants

private const val POLL_MS = 2000L
internal const val PANEL_HISTORY = 40

@Stable
class PanelRateState {
    var hz by mutableIntStateOf(-1)
    var modeHz by mutableIntStateOf(0)
    var history by mutableStateOf(emptyList<Int>())
}

val LocalPanelRate = staticCompositionLocalOf { PanelRateState() }

@Composable
fun rememberPanelRate(): PanelRateState {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state = remember { PanelRateState() }
    var resumed by remember {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(resumed) {
        if (!resumed) return@LaunchedEffect
        val display = context.getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)
        while (true) {
            val hz = withContext(Dispatchers.IO) { readPanelHz() }
            state.modeHz = display?.mode?.refreshRate?.roundToInt() ?: 0
            state.hz = hz
            if (hz > 0) {
                state.history = (state.history + hz).takeLast(PANEL_HISTORY)
            }
            delay(POLL_MS)
        }
    }
    return state
}

private fun readPanelHz(): Int = try {
    File(Constants.NODE_TEST_TE).readText().trim().toInt().takeIf { it > 0 } ?: -1
} catch (_: Exception) {
    -1
}
