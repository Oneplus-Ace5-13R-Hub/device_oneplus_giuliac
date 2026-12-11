/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.axion.compose.preferences.ClickablePreference
import com.android.axion.compose.preferences.LocalPreferencePosition
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.preferenceShape
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import org.lineageos.device.settings.R
import org.lineageos.device.settings.battery.BatteryHealth
import org.lineageos.device.settings.battery.BatteryHealthInfo
import org.lineageos.device.settings.ui.OnResume
import org.lineageos.device.settings.ui.PrefIcon
import org.lineageos.device.settings.ui.SettingsScroll

@Composable
fun batteryHealthSummary(info: BatteryHealthInfo): String? {
    if (info.health < 0) return null
    if (info.cycles < 0) return stringResource(R.string.battery_health_percent, info.health)
    return stringResource(
        R.string.battery_health_row_summary,
        info.health,
        pluralStringResource(R.plurals.battery_health_cycles, info.cycles, info.cycles),
    )
}

@Composable
fun BatteryHealthScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    var info by remember { mutableStateOf(BatteryHealth.read()) }
    var temperature by remember { mutableFloatStateOf(readTemperature(context)) }

    OnResume {
        info = BatteryHealth.read()
        temperature = readTemperature(context)
    }

    val numbers = remember { NumberFormat.getIntegerInstance() }
    val dates = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val facts = buildList {
        if (info.cycles >= 0) {
            add(R.string.battery_health_cycles_title to numbers.format(info.cycles))
        }
        info.manufactured?.let { add(R.string.battery_health_manufactured to dates.format(it)) }
        info.firstUsed?.let { add(R.string.battery_health_first_used to dates.format(it)) }
        if (info.fullMah > 0) {
            add(
                R.string.battery_health_full_now to
                    stringResource(R.string.battery_health_mah, numbers.format(info.fullMah))
            )
        }
        if (info.designMah > 0) {
            add(
                R.string.battery_health_design to
                    stringResource(R.string.battery_health_mah, numbers.format(info.designMah))
            )
        }
        if (info.silicon) {
            add(
                R.string.battery_health_cell to
                    stringResource(R.string.battery_health_cell_silicon)
            )
        }
        if (!temperature.isNaN()) {
            add(
                R.string.battery_health_temperature to
                    stringResource(R.string.battery_health_temperature_value, temperature)
            )
        }
    }

    SettingsScroll(contentPadding) {
        HealthStage(info, numbers)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (pair in facts.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((label, value) in pair) {
                        FactTile(stringResource(label), value, Modifier.weight(1f))
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        PreferenceGroup {
            val serial = info.serial
            if (serial != null) {
                item { SerialRow(serial) }
            }
            item {
                ClickablePreference(
                    title = stringResource(R.string.battery_health_info_title),
                    summary = stringResource(R.string.battery_health_info_summary),
                    customIcon = { PrefIcon(R.drawable.ic_battery_health) },
                    onClick = { openBatteryInfo(context) },
                )
            }
        }
    }
}

@Composable
private fun HealthStage(info: BatteryHealthInfo, numbers: NumberFormat) {
    val accent = colorResource(android.R.color.system_accent1_400)
    val deep = colorResource(android.R.color.system_accent1_600)
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val transition = rememberInfiniteTransition(label = "battery")
    val breath by transition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "breath",
    )
    val level = if (info.health < 0) 0f else info.health / 100f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceBright)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width / 2, size.height * 1.16f),
                        radius = size.width * 0.95f,
                    )
                )
            }
            .border(1.dp, accent.copy(alpha = 0.22f), shape)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .padding(start = 16.dp)
                    .size(width = 96.dp, height = 185.dp),
            ) {
                val line = 3.dp.toPx()
                val cap = Size(36.dp.toPx(), 9.dp.toPx())
                val outline = scheme.onSurface.copy(alpha = 0.7f)
                drawRoundRect(
                    color = outline,
                    topLeft = Offset((size.width - cap.width) / 2, 0f),
                    size = cap,
                    cornerRadius = CornerRadius(4.dp.toPx()),
                )
                val bodyTop = cap.height
                val body = Size(size.width - line, size.height - bodyTop - line / 2)
                drawRoundRect(
                    color = outline,
                    topLeft = Offset(line / 2, bodyTop),
                    size = body,
                    cornerRadius = CornerRadius(20.dp.toPx()),
                    style = Stroke(line),
                )
                val inset = line + 6.dp.toPx()
                val room = body.height - line - 12.dp.toPx()
                val filled = room * level
                if (filled > 0f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(accent, deep)),
                        topLeft = Offset(inset, bodyTop + line / 2 + 6.dp.toPx() + room - filled),
                        size = Size(size.width - inset * 2, filled),
                        cornerRadius = CornerRadius(12.dp.toPx()),
                        alpha = breath,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (info.health < 0) {
                        stringResource(R.string.battery_health_unknown)
                    } else {
                        stringResource(R.string.battery_health_percent, info.health)
                    },
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.battery_health_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    if (info.health >= 0) {
                        Box(
                            modifier = Modifier
                                .height(24.dp)
                                .border(1.dp, scheme.primary, CircleShape)
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(
                                    when {
                                        info.health >= 80 -> R.string.battery_health_good
                                        info.health >= 60 -> R.string.battery_health_fair
                                        else -> R.string.battery_health_poor
                                    }
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = scheme.primary,
                            )
                        }
                    }
                }
                if (info.fullMah > 0 && info.designMah > 0) {
                    Text(
                        text = stringResource(
                            R.string.battery_health_capacity,
                            numbers.format(info.fullMah),
                            numbers.format(info.designMah),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.battery_health_source),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun FactTile(label: String, value: String, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(scheme.surfaceBright)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = scheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun SerialRow(serial: String) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val masked = if (serial.length > 8) {
        serial.take(4) + " •••• •••• •••" + serial.takeLast(3)
    } else {
        serial
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(preferenceShape(LocalPreferencePosition.current))
            .background(scheme.surfaceBright)
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.battery_health_serial),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
            )
            Text(
                text = masked,
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        IconButton(
            onClick = {
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(
                    ClipData.newPlainText(
                        context.getString(R.string.battery_health_serial),
                        serial,
                    )
                )
                Toast.makeText(
                    context,
                    R.string.battery_health_serial_copied,
                    Toast.LENGTH_SHORT,
                ).show()
            },
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = stringResource(R.string.battery_health_serial_copy),
                tint = scheme.primary,
            )
        }
    }
}

private fun readTemperature(context: Context): Float {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
    return if (tenths == null || tenths == Int.MIN_VALUE) Float.NaN else tenths / 10f
}

private fun openBatteryInfo(context: Context) {
    try {
        context.startActivity(
            Intent()
                .setClassName("com.android.settings", "com.android.settings.SubSettings")
                .putExtra(
                    ":settings:show_fragment",
                    "com.android.settings.deviceinfo.batteryinfo.BatteryInfoFragment",
                )
        )
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
    } catch (_: SecurityException) {
        context.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
    }
}
