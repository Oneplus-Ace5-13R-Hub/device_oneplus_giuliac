/*
 * SPDX-FileCopyrightText: 2025 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import android.content.Context
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.axion.compose.preferences.ClickablePreference
import com.android.axion.compose.preferences.LocalPreferencePosition
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.SwitchPreference
import com.android.axion.compose.preferences.preferenceShape
import kotlin.math.abs
import org.lineageos.device.settings.Constants
import org.lineageos.device.settings.R
import org.lineageos.device.settings.display.DisplayModeController
import org.lineageos.device.settings.refreshrate.RefreshRateController
import org.lineageos.device.settings.refreshrate.RefreshRateMonitorService
import org.lineageos.device.settings.refreshrate.RefreshRateOverlay
import org.lineageos.device.settings.ui.AppIcon
import org.lineageos.device.settings.ui.IconListPreference
import org.lineageos.device.settings.ui.LocalPanelRate
import org.lineageos.device.settings.ui.OnResume
import org.lineageos.device.settings.ui.PANEL_HISTORY
import org.lineageos.device.settings.ui.PrefIcon
import org.lineageos.device.settings.ui.SettingsScroll
import org.lineageos.device.settings.ui.appLabel
import org.lineageos.device.settings.ui.arrayOptions
import org.lineageos.device.settings.ui.picker.AppPickerDialog
import org.lineageos.device.settings.ui.picker.ConfirmDeleteDialog
import org.lineageos.device.settings.ui.picker.RadioChoiceDialog

private const val TAG = "RefreshRateScreen"

private val LTPO_FLOORS = intArrayOf(
    RefreshRateController.REFRESH_RATE_AUTO,
    30,
    RefreshRateController.REFRESH_RATE_60,
    RefreshRateController.REFRESH_RATE_120,
)

internal fun refreshRateLabel(context: Context, fps: Int): String = when (fps) {
    0 -> context.getString(R.string.refresh_rate_auto)
    60 -> context.getString(R.string.refresh_rate_60hz)
    90 -> context.getString(R.string.refresh_rate_90hz)
    120 -> context.getString(R.string.refresh_rate_120hz)
    144 -> context.getString(R.string.refresh_rate_144hz)
    165 -> context.getString(R.string.refresh_rate_165hz)
    else -> ""
}

internal fun ltpoFloorSummary(context: Context, floor: Int): String = when {
    floor >= RefreshRateController.REFRESH_RATE_120 ->
        context.getString(R.string.ltpo_floor_off_summary)
    floor > 0 -> context.getString(R.string.ltpo_floor_summary, floor)
    else -> context.getString(R.string.ltpo_floor_auto_summary)
}

// 165 Hz idles through the stock reserve-mode table (33 Hz or 1 Hz by brightness).
// 144 Hz has no table, but its panel init turns on frame skipping, and the panel
// reports 30 Hz and then 1 Hz there.
private fun adfrSteps(modeHz: Int): IntArray = when (modeHz) {
    165 -> intArrayOf(165, 33, 1)
    144 -> intArrayOf(144, 30, 1)
    120 -> intArrayOf(120, 60, 30, 20, 10, 1)
    90 -> intArrayOf(90, 45, 30, 15, 10, 1)
    60 -> intArrayOf(60, 40, 30, 20, 10, 1)
    0 -> intArrayOf()
    else -> intArrayOf(modeHz)
}

@Composable
fun RefreshRateScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val controller = remember { RefreshRateController.getInstance(context) }
    val display = remember { DisplayModeController.getInstance(context) }
    val panel = LocalPanelRate.current
    var global by remember { mutableStateOf(controller.globalRefreshRate.toString()) }
    var floor by remember { mutableIntStateOf(controller.ltpoFloor) }
    var keyguardIdle by remember { mutableStateOf(controller.isKeyguardIdleEnabled) }
    var overlay by remember { mutableStateOf(RefreshRateOverlay.isShown()) }
    var overrides by remember { mutableStateOf(controller.appOverridesMap.toList()) }
    var hbmLock by remember { mutableStateOf(display.isHbmEnabled) }
    var showPicker by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    var editingPkg by remember { mutableStateOf<String?>(null) }
    val options = arrayOptions(context, R.array.refresh_rate_entries, R.array.refresh_rate_values)

    fun refresh() {
        global = controller.globalRefreshRate.toString()
        floor = controller.ltpoFloor
        keyguardIdle = controller.isKeyguardIdleEnabled
        overlay = RefreshRateOverlay.isShown()
        overrides = controller.appOverridesMap.toList()
        hbmLock = display.isHbmEnabled
    }

    OnResume {
        refresh()
        RefreshRateMonitorService.notifyStateChanged(context)
    }

    val listedOverrides = overrides
    val effectiveFloor = if (hbmLock) RefreshRateController.REFRESH_RATE_120 else floor

    SettingsScroll(contentPadding) {
        PanelCard(
            hz = panel.hz,
            modeHz = panel.modeHz,
            history = panel.history,
            floor = effectiveFloor,
        )

        PreferenceGroup(title = stringResource(R.string.ltpo_tile_label)) {
            item {
                FloorRow(
                    floor = effectiveFloor,
                    summary = if (hbmLock) {
                        stringResource(R.string.refresh_rate_locked_hbm)
                    } else {
                        ltpoFloorSummary(context, floor)
                    },
                    enabled = !hbmLock,
                    onSelect = { fps ->
                        controller.setLtpoFloor(fps)
                        floor = fps
                    },
                )
            }
            item {
                SwitchPreference(
                    title = stringResource(R.string.ltpo_keyguard_title),
                    summary = stringResource(R.string.ltpo_keyguard_summary),
                    checked = keyguardIdle,
                    customIcon = { PrefIcon(R.drawable.ic_lockscreen_ltpo) },
                    onCheckedChange = { idle ->
                        controller.setKeyguardIdleEnabled(idle)
                        keyguardIdle = idle
                    },
                )
            }
            item {
                SwitchPreference(
                    title = stringResource(R.string.ltpo_overlay_title),
                    summary = stringResource(R.string.ltpo_overlay_summary),
                    checked = overlay,
                    customIcon = { PrefIcon(R.drawable.ic_refresh_overlay) },
                    onCheckedChange = { show ->
                        RefreshRateOverlay.setShown(show)
                        overlay = RefreshRateOverlay.isShown()
                    },
                )
            }
        }

        PreferenceGroup(title = stringResource(R.string.refresh_rate_settings)) {
            item {
                if (hbmLock) {
                    ClickablePreference(
                        title = stringResource(R.string.refresh_rate_global_title),
                        summary = stringResource(R.string.refresh_rate_locked_hbm),
                        enabled = false,
                        customIcon = { PrefIcon(R.drawable.ic_refresh_rate) },
                        onClick = {},
                    )
                } else {
                    IconListPreference(
                        title = stringResource(R.string.refresh_rate_global_title),
                        options = options,
                        value = global,
                        onValueChange = { value ->
                            val fps = value.toIntOrNull() ?: return@IconListPreference
                            controller.globalRefreshRate = fps
                            global = value
                        },
                        icon = R.drawable.ic_refresh_rate,
                    )
                }
            }
        }

        PreferenceGroup(title = stringResource(R.string.refresh_rate_overrides_title)) {
            item {
                ClickablePreference(
                    title = stringResource(R.string.add_app),
                    summary = if (listedOverrides.isEmpty()) {
                        stringResource(R.string.no_app_overrides)
                    } else {
                        null
                    },
                    customIcon = { PrefIcon(R.drawable.ic_add) },
                    onClick = { showPicker = true },
                )
            }
            listedOverrides.forEach { (pkg, fps) ->
                item {
                    ClickablePreference(
                        title = appLabel(context, pkg).ifEmpty { pkg },
                        summary = refreshRateLabel(context, fps),
                        customIcon = { AppIcon(pkg) },
                        onClick = { editingPkg = pkg },
                        onLongClick = { pendingDelete = pkg },
                    )
                }
            }
        }
    }

    if (showPicker) {
        AppPickerDialog(
            title = stringResource(R.string.add_app),
            excluded = overrides.map { it.first }.toSet() + context.packageName,
            onPick = { pkg ->
                val fps = controller.globalRefreshRate
                controller.setAppRefreshRate(pkg, fps)
                if (Constants.DEBUG) Log.i(TAG, "Added app: $pkg with fps: $fps")
                refresh()
                RefreshRateMonitorService.notifyStateChanged(context)
                showPicker = false
            },
            onDismiss = { showPicker = false },
        )
    }
    val toDelete = pendingDelete
    if (toDelete != null) {
        ConfirmDeleteDialog(
            onConfirm = {
                controller.removeAppRefreshRate(toDelete)
                refresh()
                RefreshRateMonitorService.notifyStateChanged(context)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
    val editing = editingPkg
    if (editing != null) {
        val current = overrides.firstOrNull { it.first == editing }?.second ?: 0
        RadioChoiceDialog(
            title = appLabel(context, editing).ifEmpty { editing },
            options = options,
            selectedKey = current.toString(),
            onSelect = { value ->
                val fps = value.toIntOrNull() ?: return@RadioChoiceDialog
                controller.setAppRefreshRate(editing, fps)
                refresh()
                editingPkg = null
            },
            onDismiss = { editingPkg = null },
        )
    }
}

@Composable
internal fun LiveRateChip(hz: Int) {
    if (hz <= 0) return
    val accent = colorResource(android.R.color.system_accent1_400)
    Row(
        modifier = Modifier
            .padding(start = 8.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.5f), CircleShape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Text(
            text = "$hz Hz",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun panelStatus(hz: Int, modeHz: Int, floor: Int): String = when {
    hz <= 0 || modeHz <= 0 -> stringResource(R.string.ltpo_status_unknown)
    adfrSteps(modeHz).size == 1 -> stringResource(R.string.ltpo_status_fixed, modeHz)
    floor >= RefreshRateController.REFRESH_RATE_120 ->
        stringResource(R.string.ltpo_status_off, modeHz)
    hz >= modeHz -> stringResource(R.string.ltpo_status_full, modeHz)
    floor > 0 && hz <= floor -> stringResource(R.string.ltpo_status_floor, floor)
    hz <= 1 -> stringResource(R.string.ltpo_status_idle)
    else -> stringResource(R.string.ltpo_status_stepping)
}

@Composable
private fun PanelCard(hz: Int, modeHz: Int, history: List<Int>, floor: Int) {
    val accent = colorResource(android.R.color.system_accent1_400)
    val label = colorResource(android.R.color.system_accent1_200)
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val steps = adfrSteps(modeHz)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceBright)
            .background(
                Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset.Zero,
                    radius = 700f,
                )
            )
            .border(1.dp, accent.copy(alpha = 0.22f), shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.ltpo_panel_now).uppercase(),
                color = label,
                fontSize = 11.sp,
                letterSpacing = 1.8.sp,
                fontWeight = FontWeight.Medium,
            )
            if (modeHz > 0) {
                Text(
                    text = stringResource(R.string.ltpo_mode_tag, modeHz).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    letterSpacing = 0.6.sp,
                )
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = if (hz > 0) "$hz" else "--",
                color = scheme.onSurface,
                fontSize = 52.sp,
                lineHeight = 52.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Hz",
                style = MaterialTheme.typography.titleMedium,
                color = label,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = panelStatus(hz, modeHz, floor),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = 8.dp),
            )
        }
        Sparkline(history = history, modeHz = modeHz, floor = floor, accent = accent)
        if (steps.isNotEmpty()) {
            StepLadder(steps = steps, hz = hz, floor = floor, accent = accent)
        }
        Text(
            text = stringResource(R.string.ltpo_steps_note),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Sparkline(history: List<Int>, modeHz: Int, floor: Int, accent: Color) {
    val baseline = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
    ) {
        val top = 4.dp.toPx()
        val bottom = size.height - 2.dp.toPx()
        val maxHz = maxOf(modeHz, history.maxOrNull() ?: 0, RefreshRateController.REFRESH_RATE_120)
        fun y(v: Int) = bottom - (v.toFloat() / maxHz) * (bottom - top)
        drawLine(baseline, Offset(0f, bottom), Offset(size.width, bottom), 1.dp.toPx())
        if (floor in 1 until RefreshRateController.REFRESH_RATE_120) {
            drawLine(
                color = accent.copy(alpha = 0.45f),
                start = Offset(0f, y(floor)),
                end = Offset(size.width, y(floor)),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())),
            )
        }
        if (history.size < 2) return@Canvas
        val step = size.width / (PANEL_HISTORY - 1)
        val start = size.width - step * (history.size - 1)
        val path = Path()
        history.forEachIndexed { i, v ->
            val x = start + step * i
            if (i == 0) {
                path.moveTo(x, y(v))
            } else {
                path.lineTo(x, y(history[i - 1]))
                path.lineTo(x, y(v))
            }
        }
        drawPath(
            path = path,
            color = accent.copy(alpha = 0.3f),
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawPath(
            path = path,
            color = accent,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun StepLadder(steps: IntArray, hz: Int, floor: Int, accent: Color) {
    val scheme = MaterialTheme.colorScheme
    val current = if (hz > 0) steps.minByOrNull { abs(it - hz) } else null
    val shape = RoundedCornerShape(8.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (v in steps) {
            val on = v == current
            val blocked = floor > 0 && v < floor
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp)
                    .clip(shape)
                    .background(
                        if (on) accent.copy(alpha = 0.3f) else scheme.surfaceContainerHighest
                    )
                    .border(1.dp, if (on) accent.copy(alpha = 0.8f) else Color.Transparent, shape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "$v",
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        on -> scheme.onSurface
                        blocked -> scheme.onSurfaceVariant.copy(alpha = 0.45f)
                        else -> scheme.onSurfaceVariant
                    },
                    textDecoration = if (blocked) TextDecoration.LineThrough else null,
                )
            }
        }
    }
}

@Composable
private fun FloorRow(floor: Int, summary: String, enabled: Boolean, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(preferenceShape(LocalPreferencePosition.current))
            .background(scheme.surfaceBright)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .alpha(if (enabled) 1f else 0.38f),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                PrefIcon(R.drawable.ic_ltpo)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.ltpo_floor_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Row(
            modifier = Modifier.padding(start = 52.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (fps in LTPO_FLOORS) {
                val selected = fps == floor
                val shape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(shape)
                        .background(if (selected) scheme.primaryContainer else Color.Transparent)
                        .border(1.dp, if (selected) scheme.primary else scheme.outlineVariant, shape)
                        .clickable(enabled = enabled) { onSelect(fps) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (fps == 0) stringResource(R.string.refresh_rate_auto) else "$fps Hz",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
