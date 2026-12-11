/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon as TileIcon
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.axion.compose.preferences.ClickablePreference
import com.android.axion.compose.preferences.LocalPreferencePosition
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.preferenceShape
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import org.lineageos.device.settings.Constants
import org.lineageos.device.settings.R
import org.lineageos.device.settings.speaker.SpeakerCleaner
import org.lineageos.device.settings.speaker.SpeakerCleanerTile
import org.lineageos.device.settings.ui.PrefIcon
import org.lineageos.device.settings.ui.SettingsScroll
import org.lineageos.device.settings.ui.defaultPrefs

private enum class CleanPhase { Idle, Running, Done }

@Composable
fun SpeakerCleanerScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val prefs = remember { defaultPrefs(context) }
    val cleaner = remember { SpeakerCleaner(context) }
    var phase by remember { mutableStateOf(CleanPhase.Idle) }
    var elapsed by remember { mutableIntStateOf(0) }
    var volume by remember {
        mutableIntStateOf(
            prefs.getInt(Constants.KEY_SPEAKER_CLEAN_VOLUME, SpeakerCleaner.DEFAULT_VOLUME)
        )
    }
    var rounds by remember {
        mutableIntStateOf(prefs.getInt(Constants.KEY_SPEAKER_CLEAN_ROUNDS, 1))
    }
    var notice by remember { mutableStateOf<Int?>(null) }
    val totalMs = SpeakerCleaner.ROUND_MS * rounds
    val running = phase == CleanPhase.Running

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && phase == CleanPhase.Running) {
                cleaner.stop()
                phase = CleanPhase.Idle
                elapsed = 0
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            cleaner.stop()
        }
    }

    LaunchedEffect(phase) {
        while (phase == CleanPhase.Running) {
            elapsed = cleaner.elapsedMs()
            delay(100)
        }
    }

    fun start() {
        notice = null
        val total = totalMs
        val started = cleaner.start(volume, rounds) { completed ->
            elapsed = if (completed) total else 0
            phase = if (completed) CleanPhase.Done else CleanPhase.Idle
            if (!completed) notice = R.string.speaker_cleaner_interrupted
        }
        if (started) {
            elapsed = 0
            phase = CleanPhase.Running
        } else {
            notice = if (cleaner.inCall) {
                R.string.speaker_cleaner_in_call
            } else {
                R.string.speaker_cleaner_failed
            }
        }
    }

    SettingsScroll(contentPadding) {
        CleanerStage(
            phase = phase,
            progress = if (phase == CleanPhase.Idle) {
                0f
            } else {
                (elapsed.toFloat() / totalMs).coerceIn(0f, 1f)
            },
            seconds = if (phase == CleanPhase.Idle) {
                (totalMs + 500) / 1000
            } else {
                (totalMs - elapsed + 999) / 1000
            },
            notice = notice,
        )

        PreferenceGroup {
            item {
                VolumeRow(
                    volume = volume,
                    enabled = !running,
                    onChange = {
                        volume = it
                        prefs.edit().putInt(Constants.KEY_SPEAKER_CLEAN_VOLUME, it).apply()
                    },
                )
            }
            item {
                RoundsRow(
                    rounds = rounds,
                    enabled = !running,
                    onChange = {
                        rounds = it
                        prefs.edit().putInt(Constants.KEY_SPEAKER_CLEAN_ROUNDS, it).apply()
                    },
                )
            }
        }

        if (running) {
            OutlinedButton(
                onClick = {
                    cleaner.stop()
                    phase = CleanPhase.Idle
                    elapsed = 0
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(stringResource(R.string.speaker_cleaner_stop))
            }
        } else {
            Button(
                onClick = { start() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    stringResource(
                        if (phase == CleanPhase.Done) {
                            R.string.speaker_cleaner_again
                        } else {
                            R.string.speaker_cleaner_start
                        }
                    )
                )
            }
        }

        PreferenceGroup {
            item { TipsCard() }
        }

        PreferenceGroup {
            item {
                ClickablePreference(
                    title = stringResource(R.string.speaker_cleaner_tile_title),
                    summary = stringResource(R.string.speaker_cleaner_tile_summary),
                    customIcon = { PrefIcon(R.drawable.ic_speaker_cleaner) },
                    onClick = { requestTile(context) },
                )
            }
        }
    }
}

@Composable
private fun CleanerStage(phase: CleanPhase, progress: Float, seconds: Int, notice: Int?) {
    val accent = colorResource(android.R.color.system_accent1_400)
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val running = phase == CleanPhase.Running
    val glow = accent.copy(alpha = if (running) 0.34f else 0.22f)
    val transition = rememberInfiniteTransition(label = "cleaner")
    val wave by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing)),
        label = "wave",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceBright)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(glow, Color.Transparent),
                        center = Offset(size.width / 2, size.height * 1.16f),
                        radius = size.width * 0.95f,
                    )
                )
            }
            .border(1.dp, accent.copy(alpha = 0.22f), shape)
            .padding(top = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(148.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 8.dp.toPx()
                val arc = Size(size.width - stroke, size.height - stroke)
                val origin = Offset(stroke / 2, stroke / 2)
                drawArc(
                    color = scheme.surfaceContainerHighest,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = origin,
                    size = arc,
                    style = Stroke(stroke),
                )
                if (progress > 0f) {
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = origin,
                        size = arc,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (phase == CleanPhase.Done) {
                        stringResource(R.string.speaker_cleaner_done_short)
                    } else {
                        seconds.toString()
                    },
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                )
                if (phase != CleanPhase.Done) {
                    Text(
                        text = stringResource(
                            if (phase == CleanPhase.Idle) {
                                R.string.speaker_cleaner_seconds
                            } else {
                                R.string.speaker_cleaner_seconds_left
                            }
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            text = stringResource(
                when (phase) {
                    CleanPhase.Idle -> R.string.speaker_cleaner_ready
                    CleanPhase.Running -> R.string.speaker_cleaner_running
                    CleanPhase.Done -> R.string.speaker_cleaner_done
                }
            ),
            modifier = Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.titleMedium,
            color = scheme.onSurface,
        )
        Text(
            text = stringResource(
                notice ?: when (phase) {
                    CleanPhase.Idle -> R.string.speaker_cleaner_ready_summary
                    CleanPhase.Running -> R.string.speaker_cleaner_running_summary
                    CleanPhase.Done -> R.string.speaker_cleaner_done_summary
                }
            ),
            modifier = Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Canvas(
            modifier = Modifier
                .padding(top = 8.dp)
                .fillMaxWidth()
                .height(102.dp),
        ) {
            val line = 2.dp.toPx()
            val bodyWidth = 210.dp.toPx()
            val bottom = 48.dp.toPx()
            val radius = 28.dp.toPx()
            val middle = size.width / 2
            val outline = scheme.onSurface.copy(alpha = 0.6f)
            clipRect(top = 0f, bottom = bottom + line) {
                drawRoundRect(
                    color = outline,
                    topLeft = Offset(middle - bodyWidth / 2, -radius * 2),
                    size = Size(bodyWidth, bottom + radius * 2),
                    cornerRadius = CornerRadius(radius),
                    style = Stroke(line),
                )
            }
            val portWidth = 24.dp.toPx()
            val portHeight = 7.dp.toPx()
            drawRoundRect(
                color = outline,
                topLeft = Offset(middle - portWidth / 2, bottom - 6.dp.toPx() - portHeight),
                size = Size(portWidth, portHeight),
                cornerRadius = CornerRadius(portHeight / 2),
                style = Stroke(1.5.dp.toPx()),
            )
            drawCircle(
                color = outline,
                radius = 2.dp.toPx(),
                center = Offset(middle - 41.dp.toPx(), bottom - 10.dp.toPx()),
            )
            val slotWidth = 8.dp.toPx()
            val slotHeight = 4.dp.toPx()
            val slotGap = 4.dp.toPx()
            val grilleLeft = middle + 27.dp.toPx()
            val shake = if (running) sin(wave * 26f * PI.toFloat()) * 0.7.dp.toPx() else 0f
            for (slot in 0 until 5) {
                drawRoundRect(
                    color = scheme.onSurface,
                    topLeft = Offset(
                        grilleLeft + slot * (slotWidth + slotGap) + shake,
                        bottom - 7.dp.toPx() - slotHeight,
                    ),
                    size = Size(slotWidth, slotHeight),
                    cornerRadius = CornerRadius(slotHeight / 2),
                )
            }
            if (running) {
                val centerX = grilleLeft + (5 * slotWidth + 4 * slotGap) / 2
                val top = bottom + line
                clipRect(top = top) {
                    for (ring in 0 until 3) {
                        val travel = (wave + ring / 3f) % 1f
                        drawCircle(
                            color = accent.copy(alpha = 1f - travel),
                            radius = (12f + 48f * travel).dp.toPx(),
                            center = Offset(centerX, top),
                            style = Stroke(line),
                        )
                        drawCircle(
                            color = scheme.onSurface.copy(
                                alpha = if (travel < 0.15f) travel / 0.15f else 1f - travel,
                            ),
                            radius = 2.dp.toPx(),
                            center = Offset(
                                centerX + (ring - 1) * 17.dp.toPx(),
                                top + 4.dp.toPx() + 44.dp.toPx() * travel,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumeRow(volume: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(preferenceShape(LocalPreferencePosition.current))
            .alpha(if (enabled) 1f else 0.45f)
            .background(scheme.surfaceBright)
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.speaker_cleaner_volume),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Text(
                text = stringResource(R.string.speaker_cleaner_volume_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
        }
        IconButton(
            onClick = { onChange((volume - 10).coerceAtLeast(SpeakerCleaner.MIN_VOLUME)) },
            enabled = enabled && volume > SpeakerCleaner.MIN_VOLUME,
        ) {
            Icon(
                imageVector = Icons.Rounded.Remove,
                contentDescription = stringResource(R.string.speaker_cleaner_volume_down),
            )
        }
        Text(
            text = stringResource(R.string.speaker_cleaner_volume_value, volume),
            modifier = Modifier.width(52.dp),
            style = MaterialTheme.typography.titleMedium,
            color = scheme.primary,
            textAlign = TextAlign.Center,
        )
        IconButton(
            onClick = { onChange((volume + 10).coerceAtMost(100)) },
            enabled = enabled && volume < 100,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.speaker_cleaner_volume_up),
            )
        }
    }
}

@Composable
private fun RoundsRow(rounds: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(preferenceShape(LocalPreferencePosition.current))
            .alpha(if (enabled) 1f else 0.45f)
            .background(scheme.surfaceBright)
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.speaker_cleaner_rounds),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Text(
                text = stringResource(
                    R.string.speaker_cleaner_rounds_summary,
                    SpeakerCleaner.ROUND_MS / 1000,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
        }
        for (count in 1..SpeakerCleaner.MAX_ROUNDS) {
            val selected = count == rounds
            Box(
                modifier = Modifier
                    .size(width = 52.dp, height = 44.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) scheme.primaryContainer else scheme.surfaceContainerHighest
                    )
                    .border(2.dp, if (selected) scheme.primary else Color.Transparent, CircleShape)
                    .clickable(enabled = enabled) { onChange(count) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.speaker_cleaner_round_count, count),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TipsCard() {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(preferenceShape(LocalPreferencePosition.current))
            .background(scheme.surfaceBright)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Tip(Icons.Rounded.ArrowDownward, R.string.speaker_cleaner_tip_down)
        Tip(Icons.AutoMirrored.Rounded.VolumeUp, R.string.speaker_cleaner_tip_loud)
        Tip(Icons.Rounded.Call, R.string.speaker_cleaner_tip_call)
    }
}

@Composable
private fun Tip(icon: ImageVector, text: Int) {
    val scheme = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = scheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(text),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
        )
    }
}

private fun requestTile(context: Context) {
    val manager = context.getSystemService(StatusBarManager::class.java) ?: return
    manager.requestAddTileService(
        ComponentName(context, SpeakerCleanerTile::class.java),
        context.getString(R.string.speaker_cleaner_title),
        TileIcon.createWithResource(context, R.drawable.ic_speaker_cleaner),
        context.mainExecutor,
    ) { }
}
