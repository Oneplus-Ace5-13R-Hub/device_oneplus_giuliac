/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.SpeakerPhone
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.SwitchPreference
import kotlin.math.roundToInt
import kotlin.math.sin
import org.lineageos.device.settings.R
import org.lineageos.device.settings.audio.AudioxApps
import org.lineageos.device.settings.audio.AudioxController
import org.lineageos.device.settings.audio.AudioxMode
import org.lineageos.device.settings.audio.AudioxPreset
import org.lineageos.device.settings.audio.AudioxScene
import org.lineageos.device.settings.audio.AudioxState
import org.lineageos.device.settings.ui.OnResume
import org.lineageos.device.settings.ui.PrefIcon
import org.lineageos.device.settings.ui.SettingsScroll
import org.lineageos.device.settings.ui.appLabel

private val BAND_LABELS = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")

private fun modeIcon(mode: AudioxMode): ImageVector = when (mode) {
    AudioxMode.SMART -> Icons.Rounded.AutoAwesome
    AudioxMode.IMMERSIVE -> Icons.Rounded.SurroundSound
    AudioxMode.FIDELITY -> Icons.Rounded.HighQuality
    AudioxMode.GAME -> Icons.Rounded.SportsEsports
    AudioxMode.CUSTOM -> Icons.Rounded.Tune
}

private fun sceneName(profile: Int): Int = when (profile) {
    AudioxApps.PROFILE_MOVIE, AudioxApps.PROFILE_MOVIE_PORTRAIT -> R.string.sound_effects_scene_video
    AudioxApps.PROFILE_MUSIC -> R.string.sound_effects_scene_music
    AudioxApps.PROFILE_GAME1, AudioxApps.PROFILE_GAME2 -> R.string.sound_effects_scene_gaming
    AudioxApps.PROFILE_VOICE -> R.string.sound_effects_scene_voice
    AudioxApps.PROFILE_SHORT_VIDEO -> R.string.sound_effects_scene_short_video
    else -> R.string.sound_effects_scene_standard
}

@Composable
fun SoundEffectsScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val controller = remember { AudioxController.getInstance(context) }
    val state by controller.state.collectAsState()
    val spatialAvailable = remember { controller.isSpeakerSpatialAvailable() }
    val spatialBlocks = state.spatial && !state.headphones
    val adjustable = state.available && !spatialBlocks

    OnResume {
        controller.refresh()
    }

    SettingsScroll(contentPadding) {
        SoundStage(state)

        PreferenceGroup {
            item {
                SwitchPreference(
                    title = stringResource(R.string.sound_effects_switch),
                    summary = stringResource(
                        if (state.available) {
                            R.string.sound_effects_switch_summary
                        } else {
                            R.string.sound_effects_unavailable
                        }
                    ),
                    checked = state.enabled && !spatialBlocks,
                    enabled = state.available,
                    customIcon = { PrefIcon(R.drawable.ic_sound_effects) },
                    onCheckedChange = { controller.setEnabled(it) },
                )
            }
        }

        ModeDeck(state.mode, adjustable) { controller.setMode(it) }

        SceneRow(state.scene, adjustable) { controller.setScene(it) }

        if (state.mode == AudioxMode.CUSTOM) {
            CustomSection(state, controller, adjustable)
        }

        if (!state.headphones || spatialAvailable) {
            PreferenceGroup {
                if (!state.headphones) {
                    item {
                        SwitchPreference(
                            title = stringResource(R.string.sound_effects_boost_title),
                            summary = stringResource(R.string.sound_effects_boost_summary),
                            checked = state.speakerBoost,
                            enabled = adjustable,
                            customIcon = { PrefIcon(R.drawable.ic_sound_effects) },
                            onCheckedChange = { controller.setSpeakerBoost(it) },
                        )
                    }
                }
                if (spatialAvailable) {
                    item {
                        SwitchPreference(
                            title = stringResource(R.string.sound_effects_spatial_title),
                            summary = stringResource(R.string.sound_effects_spatial_summary),
                            checked = state.spatial,
                            enabled = state.available,
                            customIcon = { PrefIcon(R.drawable.ic_sound_effects) },
                            onCheckedChange = { controller.setSpeakerSpatialEnabled(it) },
                        )
                    }
                }
                item {
                    SwitchPreference(
                        title = stringResource(R.string.sound_effects_dolby_volume_title),
                        summary = stringResource(R.string.sound_effects_dolby_volume_summary),
                        checked = state.dolbyVolumeLeveler,
                        enabled = state.available && adjustable,
                        customIcon = { PrefIcon(R.drawable.ic_sound_effects) },
                        onCheckedChange = { controller.setDolbyVolumeLeveler(it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SceneRow(scene: AudioxScene, enabled: Boolean, onSelect: (AudioxScene) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.alpha(if (enabled) 1f else 0.38f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.sound_effects_scene_title),
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (item in AudioxScene.entries) {
                val selected = item == scene
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(if (selected) scheme.primaryContainer else scheme.surfaceBright)
                        .border(
                            1.dp,
                            if (selected) scheme.primary else scheme.outlineVariant,
                            CircleShape,
                        )
                        .clickable(enabled = enabled) { onSelect(item) }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(item.title),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun SoundStage(state: AudioxState) {
    val context = LocalContext.current
    val accent = colorResource(android.R.color.system_accent1_400)
    val label = colorResource(android.R.color.system_accent1_200)
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val active = state.available && state.blockedBy == null &&
        (!state.headphones || state.enabled)
    val status = when {
        !state.available -> stringResource(R.string.sound_effects_unavailable)
        state.spatial && !state.headphones -> stringResource(R.string.sound_effects_off_spatial)
        state.blockedBy != null -> stringResource(
            R.string.sound_effects_blocked,
            appLabel(context, state.blockedBy).ifEmpty { state.blockedBy },
        )
        !active -> stringResource(R.string.sound_effects_off_headphones)
        state.mode == AudioxMode.CUSTOM -> stringResource(state.preset.title)
        state.scene != AudioxScene.AUTO -> stringResource(state.scene.title)
        state.mode == AudioxMode.SMART && state.app != null -> stringResource(
            R.string.sound_effects_now,
            stringResource(sceneName(state.profile)),
            appLabel(context, state.app).ifEmpty { state.app },
        )
        else -> stringResource(state.mode.summary)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceBright)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = if (active) 0.26f else 0.08f),
                        Color.Transparent,
                    ),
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
                text = stringResource(R.string.sound_effects_stage_label).uppercase(),
                color = label,
                fontSize = 11.sp,
                letterSpacing = 1.8.sp,
                fontWeight = FontWeight.Medium,
            )
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.5f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (state.headphones) {
                        Icons.Rounded.Headphones
                    } else {
                        Icons.Rounded.SpeakerPhone
                    },
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = scheme.onSurface,
                )
                Text(
                    text = stringResource(
                        if (state.headphones) {
                            R.string.sound_effects_headphones
                        } else {
                            R.string.sound_effects_speaker
                        }
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurface,
                )
            }
        }
        Text(
            text = stringResource(state.mode.title),
            color = scheme.onSurface,
            fontSize = 34.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = status,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
        )
        Spectrum(
            active = active,
            accent = accent,
            gains = if (state.mode == AudioxMode.CUSTOM) state.gains else IntArray(AudioxController.BANDS),
        )
    }
}

@Composable
private fun Spectrum(active: Boolean, accent: Color, gains: IntArray) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val transition = rememberInfiniteTransition(label = "spectrum")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val level by animateFloatAsState(if (active) 1f else 0.12f, tween(400), label = "level")
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp),
    ) {
        val bars = 12
        val gap = 6.dp.toPx()
        val w = (size.width - gap * (bars - 1)) / bars
        for (i in 0 until bars) {
            val band = (i * (gains.size - 1) / (bars - 1).toFloat()).roundToInt()
            val tilt = 1f + gains.getOrElse(band) { 0 } / AudioxController.EQ_RANGE_DB.toFloat() * 0.5f
            val wave = 0.55f + 0.45f * sin(phase * (1 + i % 3) + i * 0.9f)
            val shape = 0.45f + 0.55f * sin(Math.PI.toFloat() * (i + 1) / (bars + 1))
            val h = (size.height * shape * wave * tilt * level).coerceIn(4.dp.toPx(), size.height)
            val x = i * (w + gap)
            drawRoundRect(track, Offset(x, 0f), Size(w, size.height), CornerRadius(w / 2))
            drawRoundRect(accent, Offset(x, size.height - h), Size(w, h), CornerRadius(w / 2))
        }
    }
}

@Composable
private fun ModeDeck(mode: AudioxMode, enabled: Boolean, onSelect: (AudioxMode) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.alpha(if (enabled) 1f else 0.38f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (row in AudioxMode.entries.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (m in row) {
                    ModeCard(m, selected = m == mode, enabled = enabled, onSelect = onSelect)
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RowScope.ModeCard(
    mode: AudioxMode,
    selected: Boolean,
    enabled: Boolean,
    onSelect: (AudioxMode) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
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
            .clickable(enabled = enabled) { onSelect(mode) }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = modeIcon(mode),
            contentDescription = null,
            tint = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(mode.title),
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
        )
        Text(
            text = stringResource(mode.summary),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            maxLines = 2,
        )
    }
}

@Composable
private fun CustomSection(state: AudioxState, controller: AudioxController, enabled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val accent = colorResource(android.R.color.system_accent1_400)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(scheme.surfaceBright)
            .padding(vertical = 14.dp)
            .alpha(if (enabled) 1f else 0.38f),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.sound_effects_eq_title),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(
                    if (state.headphones) {
                        R.string.sound_effects_eq_headphones
                    } else {
                        R.string.sound_effects_eq_speaker
                    }
                ),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (preset in AudioxPreset.entries) {
                val selected = preset == state.preset
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(if (selected) scheme.primaryContainer else Color.Transparent)
                        .border(
                            1.dp,
                            if (selected) scheme.primary else scheme.outlineVariant,
                            CircleShape,
                        )
                        .clickable(enabled = enabled) { controller.setPreset(preset) }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(preset.title),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    )
                }
            }
        }
        Equalizer(
            gains = state.gains,
            enabled = enabled,
            accent = accent,
            onChange = { band, db -> controller.setBand(band, db) },
        )
        if (state.preset == AudioxPreset.CUSTOM) {
            Text(
                text = stringResource(R.string.sound_effects_eq_reset),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .clip(CircleShape)
                    .clickable(enabled = enabled) { controller.resetCustom() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun Equalizer(
    gains: IntArray,
    enabled: Boolean,
    accent: Color,
    onChange: (Int, Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val range = AudioxController.EQ_RANGE_DB
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        gains.forEachIndexed { band, db ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (db > 0) "+$db" else "$db",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .pointerInput(enabled, band) {
                            if (!enabled) return@pointerInput
                            fun valueAt(y: Float): Int {
                                val clamped = y.coerceIn(0f, size.height.toFloat())
                                return (range - 2 * range * clamped / size.height).roundToInt()
                            }
                            detectVerticalDragGestures { change, _ ->
                                onChange(band, valueAt(change.position.y))
                            }
                        }
                        .pointerInput(enabled, band) {
                            if (!enabled) return@pointerInput
                            detectTapGestures { offset ->
                                val clamped = offset.y.coerceIn(0f, size.height.toFloat())
                                onChange(band, (range - 2 * range * clamped / size.height).roundToInt())
                            }
                        },
                ) {
                    val cx = size.width / 2
                    val mid = size.height / 2
                    val y = mid - db / range.toFloat() * (mid - 8.dp.toPx())
                    drawLine(scheme.outlineVariant, Offset(cx, 8.dp.toPx()), Offset(cx, size.height - 8.dp.toPx()), 4.dp.toPx())
                    drawLine(accent, Offset(cx, mid), Offset(cx, y), 4.dp.toPx())
                    drawCircle(color = accent, radius = 7.dp.toPx(), center = Offset(cx, y))
                }
                Text(
                    text = BAND_LABELS.getOrElse(band) { "" },
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}
