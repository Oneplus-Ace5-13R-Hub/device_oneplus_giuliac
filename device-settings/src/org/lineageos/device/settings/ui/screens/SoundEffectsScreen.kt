/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import android.content.Context
import android.os.Vibrator
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.SpeakerPhone
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.SwitchPreference
import kotlinx.coroutines.flow.collectAsState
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
import java.io.File

// ========================================================================
// PALETA EXCLUSIVA AureON-X — Orgánica, premium, nada estándar
// ========================================================================
private val AxBackground = Color(0xFF020305)      // negro abismo
private val AxSurface = Color(0xFF0A0C14)         // surface profundo
private val AxSurfaceElevated = Color(0xFF121520) // elevado
private val AxPrimary = Color(0xFF00F2FF)         // cian neón exclusivo
private val AxPrimarySoft = Color(0xFF00F2FF).copy(alpha = 0.10f)
private val AxAccent = Color(0xFFBC13FE)          // magenta eléctrico
private val AxAccentSoft = Color(0xFFBC13FE).copy(alpha = 0.10f)
private val AxText = Color(0xFFFFFFFF)
private val AxTextSecondary = Color(0xFF8E9AAF)
private val AxOutline = Color(0xFF1C212C)
private val AxGlow = Color(0xFF00F2FF).copy(alpha = 0.35f)
private val AxBandColor = Color(0xFF7C3AED)       // violeta para bandas

private val BAND_LABELS = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")

private fun modeIcon(mode: AudioxMode): androidx.compose.ui.graphics.vector.ImageVector = when (mode) {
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

    val vibrator = remember { context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator }
    val haptic = rememberHaptic(vibrator)

    // Vista del ecualizador: onda orgánica o deslizadores
    var eqViewMode by remember { mutableStateOf("wave") } // "wave" | "sliders"

    // Diálogos
    var showResetBandDialog by remember { mutableStateOf(false) }
    var bandToReset by remember { mutableStateOf<Int?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    OnResume {
        controller.refresh()
    }

    Column(modifier = Modifier.fillMaxSize().background(
        Brush.linearGradient(colors = listOf(AxBackground, AxSurface))
    )) {
        // ---------- Header orgánico con banner ----------
        HeaderOrganic(state)

        // ---------- Contenido scrollable ----------
        SettingsScroll(contentPadding) {
            SoundStageCard(state, adjustable, spatialAvailable, spatialBlocks)

            Spacer(Modifier.height(16.dp))

            SwitchRow(
                title = stringResource(R.string.sound_effects_switch),
                summary = stringResource(
                    if (state.available) {
                        R.string.sound_effects_switch_summary
                    } else {
                        R.string.sound_effects_unavailable
                    }
                ),
                icon = R.drawable.ic_sound_effects,
                checked = state.enabled && !spatialBlocks,
                enabled = state.available,
                onCheckedChange = { controller.setEnabled(it) },
            )

            Spacer(Modifier.height(20.dp))

            ModeSelector(state.mode, adjustable) { controller.setMode(it) }

            Spacer(Modifier.height(20.dp))

            SceneRow(state.scene, adjustable) { controller.setScene(it) }

            if (state.mode == AudioxMode.CUSTOM) {
                Spacer(Modifier.height(20.dp))
                CustomSection(
                    state = state,
                    controller = controller,
                    enabled = adjustable,
                    haptic = haptic,
                    eqViewMode = eqViewMode,
                    onViewModeChange = { eqViewMode = it },
                    onExport = { showExportDialog = true },
                    onImport = { showImportDialog = true },
                    onResetBand = { band -> bandToReset = band; showResetBandDialog = true },
                )
            }

            if (!state.headphones || spatialAvailable) {
                Spacer(Modifier.height(20.dp))
                ToggleGroup {
                    if (!state.headphones) {
                        SwitchRow(
                            title = stringResource(R.string.sound_effects_boost_title),
                            summary = stringResource(R.string.sound_effects_boost_summary),
                            icon = R.drawable.ic_sound_effects,
                            checked = state.speakerBoost,
                            enabled = adjustable,
                            onCheckedChange = { controller.setSpeakerBoost(it) },
                        )
                    }
                    if (spatialAvailable) {
                        SwitchRow(
                            title = stringResource(R.string.sound_effects_spatial_title),
                            summary = stringResource(R.string.sound_effects_spatial_summary),
                            icon = R.drawable.ic_sound_effects,
                            checked = state.spatial,
                            enabled = state.available,
                            onCheckedChange = { controller.setSpeakerSpatialEnabled(it) },
                        )
                    }
                    SwitchRow(
                        title = stringResource(R.string.sound_effects_dolby_volume_title),
                        summary = stringResource(R.string.sound_effects_dolby_volume_summary),
                        icon = R.drawable.ic_sound_effects,
                        checked = state.dolbyVolumeLeveler,
                        enabled = state.available && adjustable,
                        onCheckedChange = { controller.setDolbyVolumeLeveler(it) },
                    )
                }
            }
        }

        // Diálogo: resetear banda
        if (showResetBandDialog && bandToReset != null) {
            BandResetDialog(
                band = bandToReset!!,
                gains = state.gains,
                controller = controller,
                onDismiss = { showResetBandDialog = false; bandToReset = null },
                onConfirm = {
                    controller.setBand(bandToReset!!, 0)
                    showResetBandDialog = false
                    bandToReset = null
                },
            )
        }

        // Diálogo: exportar preset
        if (showExportDialog) {
            ExportPresetDialog(
                gains = state.gains,
                onDismiss = { showExportDialog = false },
                onExported = { showExportDialog = false },
                context = context,
            )
        }

        // Diálogo: importar preset
        if (showImportDialog) {
            ImportPresetDialog(
                onDismiss = { showImportDialog = false },
                onImported = { gains ->
                    for (i in gains.indices) controller.setBand(i, gains[i])
                    showImportDialog = false
                },
                context = context,
            )
        }
    }
}

// ========================================================================
// Haptic feedback helper
// ========================================================================
private fun rememberHaptic(vibrator: Vibrator): (() -> Unit) {
    var lastVibrate by remember { mutableStateOf(0L) }
    return {
        val now = System.currentTimeMillis()
        if (now - lastVibrate > 30) {
            lastVibrate = now
            if (vibrator.hasVibrator()) {
                vibrator.vibrate(15)
            }
        }
    }
}

// ========================================================================
// Header orgánico — banner circular con glow
// ========================================================================
@Composable
private fun HeaderOrganic(state: AudioxState) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .padding(top = 8.dp)
            .background(
                Brush.linearGradient(colors = listOf(AxBackground, AxSurface))
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Banner del usuario con glow orgánico
            Box(
                modifier = Modifier
                    .size(100.dp, 100.dp)
                    .clip(CircleShape)
                    .border(2.5.dp, AxPrimary, CircleShape)
                    .alpha(if (state.available) 1f else 0.45f)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(AxPrimary.copy(alpha = 0.25f), Color.Transparent),
                            center = Alignment.Center,
                            radius = 60f,
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.audiox_banner),
                    contentDescription = null,
                    modifier = Modifier
                        .size(86.dp, 86.dp)
                        .clip(CircleShape),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                color = AxText,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.sound_effects_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = AxTextSecondary,
            )
        }
    }
}

// ========================================================================
// Tarjeta de estado principal — onda de sonido central
// ========================================================================
@Composable
private fun SoundStageCard(
    state: AudioxState,
    adjustable: Boolean,
    spatialAvailable: Boolean,
    spatialBlocks: Boolean,
) {
    val context = LocalContext.current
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
            .clip(RoundedCornerShape(32.dp))
            .background(AxSurface)
            .border(1.5.dp, AxOutline, RoundedCornerShape(32.dp))
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.sound_effects_stage_label).uppercase(),
                color = AxPrimary,
                fontSize = 11.sp,
                letterSpacing = 2.5.sp,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AxPrimary.copy(alpha = 0.08f))
                    .border(1.dp, AxPrimary.copy(alpha = 0.35f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (state.headphones) {
                        Icons.Rounded.Headphones
                    } else {
                        Icons.Rounded.SpeakerPhone
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = AxText,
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
                    color = AxText,
                )
            }
        }
        Text(
            text = stringResource(state.mode.title),
            style = MaterialTheme.typography.displayMedium,
            color = AxText,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = status,
            style = MaterialTheme.typography.bodyMedium,
            color = AxTextSecondary,
        )
        Spectrum(
            active = active,
            gains = if (state.mode == AudioxMode.CUSTOM) state.gains else IntArray(AudioxController.BANDS),
        )
    }
}

// ========================================================================
// Selector de modos — tarjetas orgánicas redondeadas
// ========================================================================
@Composable
private fun ModeSelector(mode: AudioxMode, enabled: Boolean, onSelect: (AudioxMode) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        for (row in AudioxMode.entries.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(shape)
            .background(if (selected) AxSurfaceElevated else AxSurface)
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) AxPrimary else AxOutline,
                shape,
            )
            .clickable(enabled = enabled) { onSelect(mode) }
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = modeIcon(mode),
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = if (selected) AxPrimary else AxTextSecondary,
        )
        Text(
            text = stringResource(mode.title),
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) AxPrimary else AxText,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = stringResource(mode.summary),
            style = MaterialTheme.typography.bodySmall,
            color = AxTextSecondary,
            maxLines = 2,
        )
    }
}

// ========================================================================
// Escenas — píldoras orgánicas horizontales
// ========================================================================
@Composable
private fun SceneRow(scene: AudioxScene, enabled: Boolean, onSelect: (AudioxScene) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.sound_effects_scene_title),
            style = MaterialTheme.typography.titleMedium,
            color = AxText,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for (item in AudioxScene.entries) {
                val selected = item == scene
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(if (selected) AxPrimary else AxSurfaceElevated)
                        .border(
                            1.5.dp,
                            if (selected) AxPrimary else AxOutline,
                            CircleShape,
                        )
                        .clickable(enabled = enabled) { onSelect(item) }
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(item.title),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else AxTextSecondary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

// ========================================================================
// Sección de ecualizador — diseño orgánico
// ========================================================================
@Composable
private fun CustomSection(
    state: AudioxState,
    controller: AudioxController,
    enabled: Boolean,
    haptic: () -> Unit,
    eqViewMode: String,
    onViewModeChange: (String) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onResetBand: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(AxSurface)
            .border(1.5.dp, AxOutline, RoundedCornerShape(32.dp))
            .padding(vertical = 20.dp)
            .alpha(if (enabled) 1f else 0.5f),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Cabecera
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.sound_effects_eq_title),
                style = MaterialTheme.typography.titleMedium,
                color = AxText,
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
                color = AxTextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(
                    onClick = { onExport() },
                    enabled = enabled,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = stringResource(R.string.sound_effects_eq_export),
                        tint = if (enabled) AxPrimary else AxTextSecondary.copy(alpha = 0.4f),
                        modifier = Modifier.size(24.dp),
                    )
                }
                IconButton(
                    onClick = { onImport() },
                    enabled = enabled,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = stringResource(R.string.sound_effects_eq_import),
                        tint = if (enabled) AxPrimary else AxTextSecondary.copy(alpha = 0.4f),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        // Selector de vista — toggle orgánico
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ViewModePill(
                title = stringResource(R.string.sound_effects_eq_view_curve),
                icon = Icons.Rounded.SurroundSound,
                isSelected = eqViewMode == "wave",
                onClick = { if (eqViewMode != "wave") { haptic(); onViewModeChange("wave") } },
            )
            ViewModePill(
                title = stringResource(R.string.sound_effects_eq_view_sliders),
                icon = Icons.Rounded.Tune,
                isSelected = eqViewMode == "sliders",
                onClick = { if (eqViewMode != "sliders") { haptic(); onViewModeChange("sliders") } },
            )
        }

        // Presets rápidos — chips orgánicos
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for (preset in AudioxPreset.entries) {
                val selected = preset == state.preset
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(if (selected) AxPrimary else Color.Transparent)
                        .border(
                            1.5.dp,
                            if (selected) AxPrimary else AxOutline,
                            CircleShape,
                        )
                        .clickable(enabled = enabled) { controller.setPreset(preset) }
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(preset.title),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else AxTextSecondary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // Ecualizador según vista
        if (eqViewMode == "wave") {
            InteractiveWaveEq(
                gains = state.gains,
                enabled = enabled,
                haptic = haptic,
                onChange = { band, db -> controller.setBand(band, db) },
                onResetBand = { onResetBand(it) },
            )
        } else {
            OrganicSlidersEq(
                gains = state.gains,
                enabled = enabled,
                haptic = haptic,
                onChange = { band, db -> controller.setBand(band, db) },
                onResetBand = { onResetBand(it) },
            )
        }

        // Band Tuner orgánico
        BandTunerOrganic(
            gains = state.gains,
            enabled = enabled,
            haptic = haptic,
            onChange = { band, db -> controller.setBand(band, db) },
        )

        if (state.preset == AudioxPreset.CUSTOM) {
            Text(
                text = stringResource(R.string.sound_effects_eq_reset),
                style = MaterialTheme.typography.labelLarge,
                color = AxPrimary,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .clip(CircleShape)
                    .clickable(enabled = enabled) { controller.resetCustom() }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

// ========================================================================
// Botón de icono orgánico
// ========================================================================
@Composable
private fun IconButton(
    onClick: () -> Unit,
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .background(if (enabled) AxSurfaceElevated else AxSurface.copy(alpha = 0.3f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

// ========================================================================
// Píldora de vista orgánica
// ========================================================================
@Composable
private fun ViewModePill(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .weight(1f)
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) AxPrimary else AxSurfaceElevated)
            .border(
                if (isSelected) 1.dp else 0.dp,
                AxPrimary,
                RoundedCornerShape(16.dp),
            ),
        color = Color.Unspecified,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = if (isSelected) Color.White else AxTextSecondary,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = if (isSelected) Color.White else AxTextSecondary,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

// ========================================================================
// Deslizadores orgánicos verticales
// ========================================================================
@Composable
private fun OrganicSlidersEq(
    gains: IntArray,
    enabled: Boolean,
    haptic: () -> Unit,
    onChange: (Int, Int) -> Unit,
    onResetBand: (Int) -> Unit,
) {
    val range = AudioxController.EQ_RANGE_DB
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        gains.forEachIndexed { band, db ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (db > 0) "+$db" else "$db",
                    style = MaterialTheme.typography.labelSmall,
                    color = AxTextSecondary,
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .pointerInput(enabled, band) {
                            if (!enabled) return@pointerInput
                            fun valueAt(y: Float): Int {
                                val clamped = y.coerceIn(0f, size.height.toFloat())
                                return (range - 2 * range * clamped / size.height).roundToInt()
                            }
                            detectVerticalDragGestures { change, _ ->
                                haptic()
                                onChange(band, valueAt(change.position.y))
                            }
                        }
                        .pointerInput(enabled, band) {
                            if (!enabled) return@pointerInput
                            detectTapGestures { offset ->
                                haptic()
                                val clamped = offset.y.coerceIn(0f, size.height.toFloat())
                                onChange(band, (range - 2 * range * clamped / size.height).roundToInt())
                            }
                        },
                ) {
                    val cx = size.width / 2
                    val mid = size.height / 2
                    val y = mid - db / range.toFloat() * (mid - 8.dp.toPx())
                    drawLine(AxOutline, Offset(cx, 8.dp.toPx()), Offset(cx, size.height - 8.dp.toPx()), 2.dp.toPx())
                    drawLine(AxPrimary, Offset(cx, mid), Offset(cx, y), 2.dp.toPx())
                    drawCircle(color = AxPrimary, radius = 6.dp.toPx(), center = Offset(cx, y))
                    // Glow alrededor del punto
                    drawCircle(color = AxPrimary.copy(alpha = 0.3f), radius = 10.dp.toPx(), center = Offset(cx, y))
                }
                Text(
                    text = BAND_LABELS.getOrElse(band) { "" },
                    style = MaterialTheme.typography.labelSmall,
                    color = AxTextSecondary,
                )
                // Ajuste fino orgánico
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    FineTuneOrganic(
                        label = "-1",
                        enabled = enabled && db > -range,
                        onClick = { haptic(); onChange(band, db - 1) },
                    )
                    FineTuneOrganic(
                        label = "R",
                        enabled = enabled && db != 0,
                        onClick = { haptic(); onResetBand(band) },
                        isReset = true,
                    )
                    FineTuneOrganic(
                        label = "+1",
                        enabled = enabled && db < range,
                        onClick = { haptic(); onChange(band, db + 1) },
                    )
                }
            }
        }
    }
}

// ========================================================================
// Botón de ajuste fino orgánico
// ========================================================================
@Composable
private fun FineTuneOrganic(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    isReset: Boolean = false,
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .height(30.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .background(
                if (isReset) Color(0xFFF59E0B).copy(alpha = 0.15f) else AxSurfaceElevated,
                RoundedCornerShape(12.dp),
            )
            .border(
                if (isReset) 1.dp else 0.dp,
                Color(0xFFF59E0B),
                RoundedCornerShape(12.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isReset) Color(0xFFF59E0B) else AxTextSecondary,
            fontWeight = FontWeight.Medium,
        )
    }
}

// ========================================================================
// Curva de frecuencia orgánica — diseño fluido, no lineal
// ========================================================================
@Composable
private fun InteractiveWaveEq(
    gains: IntArray,
    enabled: Boolean,
    haptic: () -> Unit,
    onChange: (Int, Int) -> Unit,
    onResetBand: (Int) -> Unit,
) {
    val range = 12
    val bandCount = gains.size
    val hPad = 24.dp.toPx()
    val vPadTop = 30.dp.toPx()
    val vPadBottom = 56.dp.toPx()

    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var dragPoints by remember(bandCount) {
        mutableStateOf(gains.map { it.toFloat() })
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(340.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(AxSurfaceElevated)
            .border(1.5.dp, AxOutline, RoundedCornerShape(24.dp))
            .padding(16.dp)
            .pointerInput(enabled, bandCount) {
                if (!enabled) return@pointerInput
                if (bandCount > 1) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val plotW = (size.width - hPad * 2f).coerceAtLeast(1f)
                            val plotH = (size.height - vPadTop - vPadBottom).coerceAtLeast(1f)
                            val centerY = vPadTop + plotH / 2f
                            val halfPlotH = plotH / 2f
                            val stepX = plotW / (bandCount - 1).toFloat()

                            var closestIndex = -1
                            var closestDistance = Float.MAX_VALUE

                            gains.forEachIndexed { index, _ ->
                                val x = hPad + index * stepX
                                val gain = dragPoints.getOrElse(index) { 0f }
                                val normalizedGain = (gain / range.toFloat()).coerceIn(-1f, 1f)
                                val y = centerY - (normalizedGain * halfPlotH)
                                val dx = offset.x - x
                                val dy = offset.y - y
                                val distance = kotlin.math.sqrt(dx * dx + dy * dy)
                                if (distance < closestDistance && distance < 120f) {
                                    closestDistance = distance
                                    closestIndex = index
                                }
                            }

                            if (closestIndex != -1) {
                                draggedIndex = closestIndex
                                haptic()
                            }
                        },
                        onDrag = { change, _ ->
                            draggedIndex?.let { index ->
                                val plotH = (size.height - vPadTop - vPadBottom).coerceAtLeast(1f)
                                val centerY = vPadTop + plotH / 2f
                                val halfPlotH = plotH / 2f
                                val y = change.position.y
                                val normalizedGain = ((centerY - y) / halfPlotH).coerceIn(-1f, 1f)
                                val snappedGain = (normalizedGain * range.toFloat()).roundToInt().coerceIn(-range, range)
                                if (index < dragPoints.size && dragPoints[index] != snappedGain.toFloat()) {
                                    dragPoints = dragPoints.toMutableList().apply { this[index] = snappedGain.toFloat() }
                                    onChange(index, snappedGain)
                                    haptic()
                                }
                                change.consume()
                            }
                        },
                        onDragEnd = {
                            draggedIndex = null
                        },
                        onDragCancel = {
                            draggedIndex = null
                        }
                    )
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val plotW = (size.width - hPad * 2f).coerceAtLeast(1f)
            val plotH = (size.height - vPadTop - vPadBottom).coerceAtLeast(1f)
            val centerY = vPadTop + plotH / 2f
            val halfPlotH = plotH / 2f
            val stepX = plotW / (bandCount - 1).coerceAtLeast(1f).toFloat()

            // Rejilla sutil
            val gridColor = AxTextSecondary.copy(alpha = 0.06f)
            for (step in listOf(-1f, -0.5f, 0.5f, 1f)) {
                val y = centerY - step * halfPlotH
                drawLine(color = gridColor, start = Offset(hPad, y), end = Offset(size.width - hPad, y), strokeWidth = 1.dp.toPx())
            }
            drawLine(color = gridColor.copy(alpha = 0.3f), start = Offset(hPad, centerY), end = Offset(size.width - hPad, centerY), strokeWidth = 1.dp.toPx())

            // Líneas verticales por banda
            for (i in 0 until bandCount) {
                val x = hPad + i * stepX
                drawLine(color = gridColor.copy(alpha = 0.04f), start = Offset(x, vPadTop), end = Offset(x, vPadTop + plotH), strokeWidth = 0.5.dp.toPx())
            }

            // Curva fluida (spline cúbico)
            if (bandCount > 1) {
                val path = Path()
                gains.forEachIndexed { index, gain ->
                    val x = hPad + index * stepX
                    val normalizedGain = (dragPoints.getOrElse(index) { gain.toFloat() } / range.toFloat()).coerceIn(-1f, 1f)
                    val y = centerY - (normalizedGain * halfPlotH)
                    if (index == 0) {
                        path.moveTo(x, y)
                    } else {
                        val prevX = hPad + (index - 1) * stepX
                        val prevGain = dragPoints.getOrElse(index - 1) { gains[index - 1].toFloat() }
                        val prevNormalized = (prevGain / range.toFloat()).coerceIn(-1f, 1f)
                        val prevY = centerY - (prevNormalized * halfPlotH)
                        val cpX1 = prevX + stepX * 0.42f
                        val cpX2 = x - stepX * 0.42f
                        path.cubicTo(cpX1, prevY, cpX2, y, x, y)
                    }
                }

                // Relleno orgánico bajo la curva
                val fillPath = Path().apply {
                    addPath(path)
                    lineTo(hPad + plotW, vPadTop + plotH)
                    lineTo(hPad, vPadTop + plotH)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(AxPrimary.copy(alpha = 0.2f), AxAccent.copy(alpha = 0.1f), Color.Transparent),
                        startY = vPadTop,
                        endY = vPadTop + plotH,
                    )
                )

                // Línea de curva con gradiente
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(colors = listOf(AxPrimary, AxAccent, AxPrimary)),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )

                // Puntos de control orgánicos
                gains.forEachIndexed { index, gain ->
                    val x = hPad + index * stepX
                    val currentGain = dragPoints.getOrElse(index) { gain.toFloat() }
                    val normalizedGain = (currentGain / range.toFloat()).coerceIn(-1f, 1f)
                    val y = centerY - (normalizedGain * halfPlotH)
                    val isBeingDragged = draggedIndex == index

                    if (isBeingDragged) {
                        drawLine(color = AxPrimary.copy(alpha = 0.5f), start = Offset(x, centerY), end = Offset(x, y), strokeWidth = 2.dp.toPx())
                        drawCircle(color = AxPrimary.copy(alpha = 0.2f), radius = 18.dp.toPx(), center = Offset(x, y))
                    }

                    drawCircle(color = AxSurfaceElevated, radius = 5.dp.toPx() + 2.dp.toPx(), center = Offset(x, y))
                    drawCircle(color = if (isBeingDragged) AxPrimary else AxAccent, radius = 5.dp.toPx(), center = Offset(x, y))
                    if (isBeingDragged) {
                        drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = Offset(x, y))
                    }
                }
            }
        }

        // Etiquetas de frecuencia y ajuste fino debajo
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Etiquetas de frecuencia
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                gains.forEachIndexed { index, _ ->
                    val showLabel = index == 0 || index == gains.lastIndex || index % 2 == 0
                    if (showLabel) {
                        Text(
                            text = BAND_LABELS.getOrElse(index) { "" },
                            style = MaterialTheme.typography.labelSmall,
                            color = AxTextSecondary.copy(alpha = 0.8f),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            // Ajuste fino por banda
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                gains.forEachIndexed { band, db ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FineTuneOrganic(
                            label = "-1",
                            enabled = db > -range,
                            onClick = { haptic(); onChange(band, db - 1) },
                        )
                        FineTuneOrganic(
                            label = "R",
                            enabled = db != 0,
                            onClick = { haptic(); onResetBand(band) },
                            isReset = true,
                        )
                        FineTuneOrganic(
                            label = "+1",
                            enabled = db < range,
                            onClick = { haptic(); onChange(band, db + 1) },
                        )
                    }
                }
            }
        }
    }
}

// ========================================================================
// Band Tuner orgánico — ajuste de una banda a la vez
// ========================================================================
@Composable
private fun BandTunerOrganic(
    gains: IntArray,
    enabled: Boolean,
    haptic: () -> Unit,
    onChange: (Int, Int) -> Unit,
) {
    val range = AudioxController.EQ_RANGE_DB
    var selectedIndex by remember { mutableIntStateOf(0) }
    val index = selectedIndex.coerceIn(0, gains.lastIndex)
    val band = gains[index]

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(AxSurface)
            .border(1.5.dp, AxOutline, RoundedCornerShape(28.dp))
            .padding(vertical = 16.dp, horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.sound_effects_eq_tuner),
                style = MaterialTheme.typography.titleMedium,
                color = AxText,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.sound_effects_eq_band, index + 1),
                style = MaterialTheme.typography.labelMedium,
                color = AxTextSecondary,
            )
        }

        // Selector de banda
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BandStepOrganic(
                icon = androidx.compose.material.icons.rounded.ChevronLeft,
                enabled = enabled && index > 0,
                onClick = { haptic(); selectedIndex = index - 1 },
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (band > 0) "+$band dB" else "$band dB",
                    style = MaterialTheme.typography.displaySmall,
                    color = if (band > 0) Color(0xFF22D3EE) else if (band < 0) Color(0xFFF59E0B) else AxText,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${index + 1} / ${gains.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AxTextSecondary,
                )
            }

            BandStepOrganic(
                icon = androidx.compose.material.icons.rounded.ChevronRight,
                enabled = enabled && index < gains.lastIndex,
                onClick = { haptic(); selectedIndex = index + 1 },
            )
        }

        Spacer(Modifier.height(8.dp))

        // Botones de ajuste fino
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BandAdjustOrganic(
                label = stringResource(R.string.sound_effects_eq_decrement),
                enabled = enabled && band > -range,
                onClick = { haptic(); onChange(index, band - 1) },
            )
            BandAdjustOrganic(
                label = stringResource(R.string.sound_effects_eq_reset_band),
                enabled = enabled && band != 0,
                onClick = { haptic(); onChange(index, 0) },
            )
            BandAdjustOrganic(
                label = stringResource(R.string.sound_effects_eq_increment),
                enabled = enabled && band < range,
                onClick = { haptic(); onChange(index, band + 1) },
            )
        }
    }
}

// ========================================================================
// Paso de banda orgánico
// ========================================================================
@Composable
private fun BandStepOrganic(
    icon: androidx.compose.material.icons.rounded.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .background(if (enabled) AxSurfaceElevated else AxSurface.copy(alpha = 0.3f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = if (enabled) AxPrimary else AxTextSecondary.copy(alpha = 0.4f),
        )
    }
}

// ========================================================================
// Ajuste de banda orgánico
// ========================================================================
@Composable
private fun BandAdjustOrganic(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .height(52.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .background(if (enabled) AxSurfaceElevated else AxSurface.copy(alpha = 0.3f), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) AxText else AxTextSecondary.copy(alpha = 0.4f),
            fontWeight = FontWeight.Medium,
        )
    }
}

// ========================================================================
// Diálogo: resetear banda
// ========================================================================
@Composable
private fun BandResetDialog(
    band: Int,
    gains: IntArray,
    controller: AudioxController,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(320.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(AxSurface)
                .border(1.5.dp, AxOutline, RoundedCornerShape(28.dp))
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.sound_effects_eq_band, band + 1),
                style = MaterialTheme.typography.titleMedium,
                color = AxText,
            )
            Text(
                text = "Current gain: ${if (gains[band] > 0) "+" else ""}${gains[band]} dB",
                style = MaterialTheme.typography.bodyMedium,
                color = AxTextSecondary,
            )
            Text(
                text = stringResource(R.string.sound_effects_eq_reset_band),
                style = MaterialTheme.typography.labelMedium,
                color = AxTextSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    onClick = { onDismiss() },
                ) {
                    Text(text = "Cancel", color = AxTextSecondary)
                }
                TextButton(
                    onClick = { onConfirm() },
                ) {
                    Text(text = "Reset", color = Color(0xFFF59E0B))
                }
            }
        }
    }
}

// ========================================================================
// Diálogo: exportar preset
// ========================================================================
@Composable
private fun ExportPresetDialog(
    gains: IntArray,
    onDismiss: () -> Unit,
    onExported: () -> Unit,
    context: Context,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(360.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(AxSurface)
                .border(1.5.dp, AxOutline, RoundedCornerShape(28.dp))
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.sound_effects_eq_export),
                style = MaterialTheme.typography.titleMedium,
                color = AxText,
            )
            Text(
                text = "Save your AureON-X equalizer curve as a preset file.",
                style = MaterialTheme.typography.bodySmall,
                color = AxTextSecondary,
            )
            Text(
                text = "AureON-X_EQ.json",
                style = MaterialTheme.typography.labelMedium,
                color = AxPrimary,
                fontWeight = FontWeight.Medium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    onClick = { onDismiss() },
                ) {
                    Text(text = "Cancel", color = AxTextSecondary)
                }
                TextButton(
                    onClick = {
                        exportPresetToFile(context, gains, "AureON-X_EQ")
                        onExported()
                    },
                ) {
                    Text(text = "Export", color = AxPrimary)
                }
            }
        }
    }
}

// ========================================================================
// Diálogo: importar preset
// ========================================================================
@Composable
private fun ImportPresetDialog(
    onDismiss: () -> Unit,
    onImported: (IntArray) -> Unit,
    context: Context,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(360.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(AxSurface)
                .border(1.5.dp, AxOutline, RoundedCornerShape(28.dp))
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.sound_effects_eq_import),
                style = MaterialTheme.typography.titleMedium,
                color = AxText,
            )
            Text(
                text = "Import an AureON-X equalizer preset from a JSON file.",
                style = MaterialTheme.typography.bodySmall,
                color = AxTextSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    onClick = { onDismiss() },
                ) {
                    Text(text = "Cancel", color = AxTextSecondary)
                }
                TextButton(
                    onClick = {
                        val imported = importPresetFromFile(context)
                        if (imported != null) {
                            onImported(imported)
                        }
                    },
                ) {
                    Text(text = "Import", color = AxPrimary)
                }
            }
        }
    }
}

// ========================================================================
// Utilidades de exportar/importar preset (JSON)
// ========================================================================
private fun exportPresetToFile(context: Context, gains: IntArray, fileName: String) {
    try {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        val file = File(dir, "${fileName.replace(" ", "_")}.json")
        val json = buildString {
            append("{\n")
            append("  \"name\": \"$fileName\",\n")
            append("  \"gains\": [")
            append(gains.joinToString(","))
            append("]\n")
            append("}\n")
        }
        file.writeText(json)
    } catch (e: Exception) {
        // silencioso
    }
}

private fun importPresetFromFile(context: Context): IntArray? {
    try {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        val files = dir.listFiles()?.filter { it.extension == "json" } ?: return null
        if (files.isEmpty()) return null
        val latest = files.maxByOrNull { it.lastModified() } ?: return null
        val content = latest.readText()
        val start = content.indexOf("[")
        val end = content.lastIndexOf("]")
        if (start < 0 || end < 0 || end <= start) return null
        val inner = content.substring(start + 1, end)
        val gains = inner.split(",").map { it.trim().toIntOrNull() }.filterNotNull().toIntArray()
        return if (gains.isEmpty()) null else gains
    } catch (e: Exception) {
        return null
    }
}

// ========================================================================
// Analizador de espectro animado — ondas orgánicas
// ========================================================================
@Composable
private fun Spectrum(active: Boolean, gains: IntArray) {
    val transition = rememberInfiniteTransition(label = "spectrum")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Restart),
        label = "phase",
    )
    val level by animateFloatAsState(if (active) 1f else 0.08f, tween(400), label = "level")
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp),
    ) {
        val bars = 14
        val gap = 7.dp.toPx()
        val w = (size.width - gap * (bars - 1)) / bars
        for (i in 0 until bars) {
            val band = (i * (gains.size - 1) / (bars - 1).toFloat()).roundToInt()
            val tilt = 1f + gains.getOrElse(band) { 0 } / AudioxController.EQ_RANGE_DB.toFloat() * 0.4f
            val wave = 0.5f + 0.5f * sin(phase * (1 + i % 3) + i * 1.0f)
            val shape = 0.4f + 0.6f * sin(Math.PI.toFloat() * (i + 1) / (bars + 1))
            val h = (size.height * shape * wave * tilt * level).coerceIn(4.dp.toPx(), size.height)
            val x = i * (w + gap)
            drawRoundRect(AxOutline.copy(alpha = 0.3f), Offset(x, 0f), Size(w, size.height), CornerRadius(w / 2))
            drawRoundRect(AxPrimary, Offset(x, size.height - h), Size(w, h), CornerRadius(w / 2))
            // Glow en la punta de cada barra
            drawRoundRect(AxPrimary.copy(alpha = 0.4f), Offset(x, size.height - h - 2.dp.toPx()), Size(w, 2.dp.toPx()), CornerRadius(1.dp.toPx()))
        }
    }
}

// ========================================================================
// Fila de switch con estilo orgánico
// ========================================================================
@Composable
private fun SwitchRow(
    title: String,
    summary: String,
    icon: Int,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    PreferenceGroup {
        item {
            SwitchPreference(
                title = title,
                summary = summary,
                checked = checked,
                enabled = enabled,
                customIcon = { PrefIcon(icon) },
                onCheckedChange = onCheckedChange,
            )
        }
    }
}

// ========================================================================
// Grupo de toggles con tarjeta orgánica
// ========================================================================
@Composable
private fun ToggleGroup(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(AxSurface)
            .border(1.5.dp, AxOutline, RoundedCornerShape(28.dp))
            .padding(vertical = 16.dp),
    ) {
        content()
    }
}
