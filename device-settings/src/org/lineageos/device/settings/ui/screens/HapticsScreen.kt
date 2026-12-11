/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.VibrationEffect
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.axion.compose.preferences.LocalPreferencePosition
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.SliderPreference
import com.android.axion.compose.preferences.SwitchPreference
import com.android.axion.compose.preferences.preferenceShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.lineageos.device.settings.R
import org.lineageos.device.settings.haptics.HapticProfile
import org.lineageos.device.settings.haptics.HapticSounds
import org.lineageos.device.settings.haptics.HapticWave
import org.lineageos.device.settings.haptics.HapticWaves
import org.lineageos.device.settings.haptics.SoundEnvelope
import org.lineageos.device.settings.haptics.SoundPreview
import org.lineageos.device.settings.haptics.VibrationControls
import org.lineageos.device.settings.ui.OnResume
import org.lineageos.device.settings.ui.PrefIcon
import org.lineageos.device.settings.ui.SettingsScroll
import kotlin.math.roundToInt

private const val WINDOW_MS = 70f

private class Lane(val key: String, val label: Int, val chip: Int, val effect: Int)

private val LANES = listOf(
    Lane("click", R.string.haptics_click, R.string.haptics_click, VibrationEffect.EFFECT_CLICK),
    Lane("tick", R.string.haptics_tick, R.string.haptics_tick, VibrationEffect.EFFECT_TICK),
    Lane("heavy", R.string.haptics_heavy, R.string.haptics_heavy_click, VibrationEffect.EFFECT_HEAVY_CLICK),
)

private class SoundKind(val type: Int, val title: Int)

private val SOUNDS = listOf(
    SoundKind(RingtoneManager.TYPE_RINGTONE, R.string.haptics_ringtone),
    SoundKind(RingtoneManager.TYPE_NOTIFICATION, R.string.haptics_notification),
    SoundKind(RingtoneManager.TYPE_ALARM, R.string.haptics_alarm),
)

private class Intensity(val key: String, val title: Int)

private val INTENSITIES = listOf(
    Intensity(Settings.System.HAPTIC_FEEDBACK_INTENSITY, R.string.haptics_touch_vibration),
    Intensity(Settings.System.RING_VIBRATION_INTENSITY, R.string.haptics_ring_vibration),
    Intensity(Settings.System.NOTIFICATION_VIBRATION_INTENSITY, R.string.haptics_notification_vibration),
    Intensity(Settings.System.ALARM_VIBRATION_INTENSITY, R.string.haptics_alarm_vibration),
    Intensity(Settings.System.MEDIA_VIBRATION_INTENSITY, R.string.haptics_media_vibration),
)

@Composable
fun HapticsScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    var profile by remember { mutableStateOf(HapticProfile.get()) }
    var flash by remember { mutableStateOf<String?>(null) }
    var flashTick by remember { mutableIntStateOf(0) }
    var uris by remember {
        mutableStateOf(SOUNDS.map { HapticSounds.current(context, it.type) })
    }
    var playing by remember { mutableStateOf<Int?>(null) }
    val preview = remember { SoundPreview(context) }
    var pickerType by remember { mutableStateOf<Int?>(null) }

    DisposableEffect(Unit) {
        onDispose { preview.stop() }
    }

    LaunchedEffect(flashTick) {
        if (flash != null) {
            delay(450)
            flash = null
        }
    }

    OnResume {
        profile = HapticProfile.get()
        uris = SOUNDS.map { HapticSounds.current(context, it.type) }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val type = pickerType ?: return@rememberLauncherForActivityResult
        pickerType = null
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.getParcelableExtra(
            RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
            Uri::class.java,
        )
        RingtoneManager.setActualDefaultRingtoneUri(context, type, uri)
        uris = SOUNDS.map { HapticSounds.current(context, it.type) }
    }

    SettingsScroll(contentPadding) {
        StyleStage(
            profile = profile,
            flash = flash,
            onFeel = { lane ->
                HapticProfile.play(context, lane.effect)
                flash = lane.key
                flashTick++
            },
        )

        StyleDeck(
            profile = profile,
            onSelect = { selected ->
                HapticProfile.set(context, selected)
                profile = selected
                HapticProfile.play(context, VibrationEffect.EFFECT_CLICK)
            },
        )

        PreferenceGroup(title = stringResource(R.string.haptics_intensity_title)) {
            INTENSITIES.forEach { intensity ->
                item { IntensityRow(intensity) }
            }
        }

        PreferenceGroup(title = stringResource(R.string.haptics_switches_title)) {
            item { SystemSwitch(Settings.System.HAPTIC_FEEDBACK_ENABLED, R.string.haptics_feedback_title, R.string.haptics_feedback_summary) }
            item { LevelSwitch(Settings.System.HARDWARE_HAPTIC_FEEDBACK_INTENSITY, R.string.haptics_system_title, R.string.haptics_system_summary) }
            item { SystemSwitch(Settings.System.KEYBOARD_VIBRATION_ENABLED, R.string.haptics_keyboard_title, R.string.haptics_keyboard_summary, default = true) }
            item { LevelSwitch(Settings.System.GESTURE_INPUT_VIBRATION_INTENSITY, R.string.haptics_gesture_title, R.string.haptics_gesture_summary) }
            item { SecureSwitch(Settings.Secure.STATUS_BAR_SHOW_VIBRATE_ICON, R.string.haptics_icon_title, R.string.haptics_icon_summary, default = false) }
            item { FingerprintSwitch() }
        }

        PreferenceGroup(title = stringResource(R.string.haptics_sounds_title)) {
            item { MotorRow() }
            SOUNDS.forEachIndexed { index, kind ->
                item {
                    SoundRow(
                        kind = kind,
                        uri = uris[index],
                        playing = playing == index,
                        preview = preview,
                        onToggle = {
                            val uri = uris[index]
                            if (playing == index || uri == null) {
                                preview.stop()
                                playing = null
                            } else {
                                playing = index
                                preview.play(uri, HapticSounds.usage(kind.type)) {
                                    if (playing == index) playing = null
                                }
                            }
                        },
                        onPick = {
                            preview.stop()
                            playing = null
                            pickerType = kind.type
                            picker.launch(
                                Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, kind.type)
                                    .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, uris[index])
                                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
                                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun IntensityRow(intensity: Intensity) {
    val context = LocalContext.current
    var value by remember { mutableFloatStateOf(VibrationControls.level(context, intensity.key).toFloat()) }
    OnResume { value = VibrationControls.level(context, intensity.key).toFloat() }
    SliderPreference(
        title = stringResource(intensity.title),
        summary = intensityLabel(value.toInt()),
        value = value,
        onValueChange = { value = it },
        onValueChangeFinished = {
            VibrationControls.setLevel(context, intensity.key, value.roundToInt())
        },
        valueRange = 0f..3f,
        steps = 2,
        displayValue = intensityLabel(value.toInt()),
    )
}

@Composable
private fun intensityLabel(value: Int): String = stringResource(
    when (value) {
        0 -> R.string.haptics_off
        1 -> R.string.haptics_light
        3 -> R.string.haptics_strong
        else -> R.string.haptics_medium
    },
)

@Composable
private fun SystemSwitch(key: String, title: Int, summary: Int, default: Boolean = true) {
    val context = LocalContext.current
    var checked by remember { mutableStateOf(VibrationControls.enabled(context, key, default)) }
    OnResume { checked = VibrationControls.enabled(context, key, default) }
    SwitchPreference(
        title = stringResource(title),
        summary = stringResource(summary),
        checked = checked,
        onCheckedChange = {
            checked = it
            VibrationControls.setEnabled(context, key, it)
        },
    )
}

@Composable
private fun LevelSwitch(key: String, title: Int, summary: Int) {
    val context = LocalContext.current
    var checked by remember { mutableStateOf(VibrationControls.level(context, key) > 0) }
    OnResume { checked = VibrationControls.level(context, key) > 0 }
    SwitchPreference(
        title = stringResource(title),
        summary = stringResource(summary),
        checked = checked,
        onCheckedChange = {
            checked = it
            VibrationControls.setLevel(context, key, if (it) 2 else 0)
        },
    )
}

@Composable
private fun SecureSwitch(key: String, title: Int, summary: Int, default: Boolean) {
    val context = LocalContext.current
    var checked by remember { mutableStateOf(VibrationControls.secureEnabled(context, key, default)) }
    OnResume { checked = VibrationControls.secureEnabled(context, key, default) }
    SwitchPreference(
        title = stringResource(title),
        summary = stringResource(summary),
        checked = checked,
        onCheckedChange = {
            checked = it
            VibrationControls.setSecureEnabled(context, key, it)
        },
    )
}

@Composable
private fun FingerprintSwitch() {
    val context = LocalContext.current
    var checked by remember { mutableStateOf(VibrationControls.fingerprint()) }
    OnResume { checked = VibrationControls.fingerprint() }
    SwitchPreference(
        title = stringResource(R.string.haptics_fingerprint_title),
        summary = stringResource(R.string.haptics_fingerprint_summary),
        checked = checked,
        onCheckedChange = {
            checked = it
            VibrationControls.setFingerprint(it)
        },
    )
}

@Composable
private fun StyleStage(profile: String, flash: String?, onFeel: (Lane) -> Unit) {
    val context = LocalContext.current
    val accent = colorResource(android.R.color.system_accent1_400)
    val label = colorResource(android.R.color.system_accent1_200)
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val waves = HapticProfile.style(profile).waves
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
                text = stringResource(R.string.haptics_style_title).uppercase(),
                color = label,
                fontSize = 11.sp,
                letterSpacing = 1.8.sp,
                fontWeight = FontWeight.Medium,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(HapticProfile.style(profile).title).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    letterSpacing = 0.6.sp,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f))
                        .clickable { HapticProfile.play(context, VibrationEffect.EFFECT_CLICK) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.haptics_play),
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        for (lane in LANES) {
            val wave = waves[lane.key]
            val lit = flash == lane.key
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onFeel(lane) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.width(76.dp)) {
                    Text(
                        text = stringResource(lane.label),
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    if (wave != null) {
                        Text(
                            text = stringResource(R.string.haptics_ms, wave.ms),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
                WaveLane(
                    wave = wave,
                    accent = accent,
                    lit = lit,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (lane in LANES) {
                val lit = flash == lane.key
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(if (lit) accent.copy(alpha = 0.3f) else scheme.surfaceContainerHighest)
                        .border(1.dp, if (lit) accent else Color.Transparent, CircleShape)
                        .clickable { onFeel(lane) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(lane.chip),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.haptics_stage_note),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WaveLane(wave: HapticWave?, accent: Color, lit: Boolean, modifier: Modifier) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val baseline = MaterialTheme.colorScheme.outlineVariant
    val glow by animateFloatAsState(
        targetValue = if (lit) 1f else 0f,
        animationSpec = tween(if (lit) 60 else 420),
        label = "glow",
    )
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(track),
    ) {
        val mid = size.height / 2
        drawLine(baseline, Offset(0f, mid), Offset(size.width, mid), 1.dp.toPx())
        if (wave == null) return@Canvas
        val step = size.width * HapticWaves.BIN_MS / WINDOW_MS
        val amp = mid - 3.dp.toPx()
        val path = wavePath(wave.samples, step, mid, amp)
        drawPath(path, accent.copy(alpha = 0.3f + 0.45f * glow))
        drawPath(path, accent, style = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round))
    }
}

private fun wavePath(samples: FloatArray, step: Float, mid: Float, amp: Float): Path =
    Path().apply {
        moveTo(0f, mid)
        samples.forEachIndexed { i, v -> lineTo(step * (i + 0.5f), mid - v * amp) }
        lineTo(step * samples.size, mid)
        close()
    }

@Composable
private fun StyleDeck(profile: String, onSelect: (String) -> Unit) {
    val accent = colorResource(android.R.color.system_accent1_400)
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in HapticProfile.STYLES.chunked(3)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (style in row) {
                    val selected = style.value == profile
                    val shape = RoundedCornerShape(18.dp)
                    val tick = style.waves["tick"]
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .background(if (selected) scheme.primaryContainer else scheme.surfaceBright)
                            .border(
                                if (selected) 2.dp else 1.dp,
                                if (selected) scheme.primary else scheme.outlineVariant,
                                shape,
                            )
                            .clickable { onSelect(style.value) }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Canvas(
                            modifier = Modifier
                                .width(72.dp)
                                .height(22.dp),
                        ) {
                            if (tick == null) return@Canvas
                            val mid = size.height / 2
                            val path = wavePath(tick.samples, size.width / tick.samples.size, mid, mid - 1.dp.toPx())
                            drawPath(path, if (selected) accent else scheme.onSurfaceVariant.copy(alpha = 0.6f))
                        }
                        Text(
                            text = stringResource(style.title),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(style.tag),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun MotorRow() {
    val scheme = MaterialTheme.colorScheme
    val motor = remember { HapticSounds.motorHz() }
    val set = remember { HapticSounds.setHz() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(preferenceShape(LocalPreferencePosition.current))
            .background(scheme.surfaceBright)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            PrefIcon(R.drawable.ic_haptics)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (motor != null) {
                    stringResource(R.string.haptics_motor, motor, set)
                } else {
                    stringResource(R.string.haptics_motor_unknown, set)
                },
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Text(
                text = stringResource(R.string.haptics_sounds_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SoundRow(
    kind: SoundKind,
    uri: Uri?,
    playing: Boolean,
    preview: SoundPreview,
    onToggle: () -> Unit,
    onPick: () -> Unit,
) {
    val context = LocalContext.current
    val accent = colorResource(android.R.color.system_accent1_400)
    val scheme = MaterialTheme.colorScheme
    val title = remember(uri) { HapticSounds.title(context, uri) }
    val envelope by produceState<SoundEnvelope?>(null, uri) {
        value = uri?.let { withContext(Dispatchers.IO) { HapticSounds.envelope(context, it) } }
    }
    var progress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing, envelope) {
        progress = 0f
        val total = envelope?.durationMs ?: return@LaunchedEffect
        while (playing && total > 0) {
            progress = (preview.positionMs.toFloat() / total).coerceIn(0f, 1f)
            delay(50)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(preferenceShape(LocalPreferencePosition.current))
            .background(scheme.surfaceBright)
            .clickable(onClick = onPick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (playing) accent else scheme.surfaceContainerHighest)
                .clickable(enabled = uri != null, onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(
                    if (playing) R.string.haptics_pause else R.string.haptics_play,
                ),
                tint = if (playing) scheme.surface else scheme.onSurface,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(kind.title),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                val env = envelope
                if (env != null) {
                    Text(
                        text = stringResource(R.string.haptics_seconds, env.durationMs / 1000f),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = title ?: stringResource(R.string.haptics_none),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val env = envelope
            if (env != null) {
                Spacer(Modifier.height(6.dp))
                SoundWaves(env, accent, if (playing) progress else -1f)
            }
        }
    }
}

@Composable
private fun SoundWaves(envelope: SoundEnvelope, accent: Color, progress: Float) {
    val scheme = MaterialTheme.colorScheme
    val muted = scheme.onSurfaceVariant.copy(alpha = 0.55f)
    val head = scheme.onSurface
    val haptic = envelope.haptic
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Bars(envelope.audio, muted, progress, head)
        if (haptic != null) {
            Bars(haptic, accent, progress, head)
        } else {
            Text(
                text = stringResource(R.string.haptics_no_vibration),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Bars(values: FloatArray, color: Color, progress: Float, head: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp),
    ) {
        val step = size.width / values.size
        val mid = size.height / 2
        val bar = (step * 0.6f).coerceAtLeast(1f)
        values.forEachIndexed { i, v ->
            val h = (v * mid).coerceAtLeast(0.5f)
            val x = step * (i + 0.5f)
            drawLine(color, Offset(x, mid - h), Offset(x, mid + h), bar)
        }
        if (progress >= 0f) {
            val x = size.width * progress
            drawLine(head, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
        }
    }
}
