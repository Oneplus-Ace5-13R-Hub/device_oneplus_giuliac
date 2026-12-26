/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.banner

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import org.lineageos.device.settings.R
import org.lineageos.device.settings.ui.LocalPanelRate
import java.util.Locale

/** Layout is in units of a 358-wide banner. */
private const val DESIGN_W = 358f

/** Aspect ratio (width / height) of the banner artwork (1600 x 639). */
private const val BANNER_IMAGE_ASPECT = 1600f / 639f

/** Height / width aspect ratio of the AureON-X banner artwork (1600 x 639). */
internal const val AUDIOX_BANNER_ASPECT = 639f / 1600f

/** Height reserved under the artwork for the gauge row: 6 + 73 + 6 units. */
private const val GAUGE_BAR_UNITS = 85f

/** Expanded card aspect ratio (height / width): artwork plus the gauge bar. */
internal const val BANNER_ASPECT = 1f / BANNER_IMAGE_ASPECT + GAUGE_BAR_UNITS / DESIGN_W

private const val PANEL_MAX_HZ = 120f
private const val PANEL_MIN_ARC = 0.03f

private val COL_LABEL = Color(0xFFA9AEB5)
private val COL_VALUE = Color.White
private val COL_TRACK = Color.White.copy(alpha = 0.09f)
private val CARD_BASE = Color(0xFF070512)

private val Poppins = FontFamily(Font(R.font.poppins_semibold, FontWeight.SemiBold))

private val Tight = TextStyle(
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.Both,
    ),
)

/** Expanded header: artwork on top with the four live ring gauges underneath. */
@Composable
fun LiveBanner(
    modifier: Modifier = Modifier,
    active: Boolean = true,
    isAureONX: Boolean = false,
) {
    if (isAureONX) {
        Image(
            painter = painterResource(R.drawable.audiox_banner),
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Fit,
        )
        return
    }
    val context = LocalContext.current
    val density = LocalDensity.current
    val accent = colorResource(android.R.color.system_accent1_400)
    val panel = LocalPanelRate.current
    val panelHz = if (active) panel.hz else -1
    val panelMode = if (active) panel.modeHz else 0
    var snap by remember { mutableStateOf(BannerSnapshot()) }
    var health by remember { mutableIntStateOf(-1) }
    DisposableEffect(active) {
        if (active) {
            snap = BannerFacts.readVolatile(context)
            if (health < 0) {
                health = BannerFacts.readHealth()
            }
        }
        onDispose { }
    }
    BoxWithConstraints(modifier.cardBackground(accent)) {
        val u = maxWidth / DESIGN_W
        val ts = { n: Float -> with(density) { (u * n).toSp() } }
        Image(
            painter = painterResource(R.drawable.device_settings_banner),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .aspectRatio(BANNER_IMAGE_ASPECT),
            contentScale = ContentScale.Fit,
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = u * 14, end = u * 14, bottom = u * 6),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Gauge(
                progress = ratio(snap.ramUsedGb, snap.ramTotalGb),
                big = if (snap.ramTotalGb <= 0f) "--"
                else String.format(Locale.US, "%.1fG", snap.ramUsedGb),
                small = if (snap.ramTotalGb <= 0f) ""
                else String.format(Locale.US, "of %.0fG", snap.ramTotalGb),
                label = "RAM",
                u = u,
                ts = ts,
                accent = accent,
            )
            Gauge(
                progress = if (panelHz <= 0) 0f
                else (panelHz / PANEL_MAX_HZ).coerceIn(PANEL_MIN_ARC, 1f),
                big = if (panelHz <= 0) "--" else "${panelHz}Hz",
                small = when {
                    panelHz <= 0 || panelMode <= 0 -> ""
                    panelHz < panelMode -> "LTPO idle"
                    else -> "of ${panelMode}Hz"
                },
                label = "PANEL",
                u = u,
                ts = ts,
                accent = accent,
            )
            Gauge(
                progress = snap.batteryPct.coerceAtLeast(0) / 100f,
                big = if (snap.batteryPct < 0) "--" else "${snap.batteryPct}%",
                small = if (snap.batteryTemp.isNaN()) ""
                else String.format(Locale.US, "%.1f°C", snap.batteryTemp),
                label = "BATTERY",
                u = u,
                ts = ts,
                accent = accent,
            )
            Gauge(
                progress = health.coerceAtLeast(0) / 100f,
                big = if (health < 0) "--" else "$health%",
                small = "capacity",
                label = "HEALTH",
                u = u,
                ts = ts,
                accent = accent,
            )
        }
    }
}

/** Collapsed header: center crop of the artwork with the live battery ring. */
@Composable
fun CollapsedBanner(
    modifier: Modifier = Modifier,
    active: Boolean = true,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val accent = colorResource(android.R.color.system_accent1_400)
    var battery by remember { mutableIntStateOf(-1) }
    DisposableEffect(active) {
        if (active) {
            battery = BannerFacts.readVolatile(context).batteryPct
        }
        onDispose { }
    }
    BoxWithConstraints(modifier) {
        val u = maxWidth / DESIGN_W
        val ts = { n: Float -> with(density) { (u * n).toSp() } }
        Image(
            painter = painterResource(R.drawable.device_settings_banner),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = u * 12)
                .size(u * 46)
                .background(Color.Black.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(u * 38)) {
                drawGauge(
                    progress = battery.coerceAtLeast(0) / 100f,
                    radius = size.width * 25f / 60f,
                    stroke = size.width * 6f / 60f,
                    color = accent,
                    track = Color.White.copy(alpha = 0.12f),
                )
            }
            Text(
                text = if (battery < 0) "--" else "$battery",
                color = COL_VALUE,
                fontFamily = Poppins,
                fontWeight = FontWeight.SemiBold,
                fontSize = ts(11f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun Gauge(
    progress: Float,
    big: String,
    small: String,
    label: String,
    u: Dp,
    ts: (Float) -> TextUnit,
    accent: Color,
) {
    Column(
        modifier = Modifier.width(u * 70),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(u * 58),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawGauge(
                    progress = progress,
                    radius = size.width * 26f / 60f,
                    stroke = size.width * 4.5f / 60f,
                    color = accent,
                    track = COL_TRACK,
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(u * 3),
            ) {
                Text(
                    text = big,
                    color = COL_VALUE,
                    fontFamily = Poppins,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = ts(14f),
                    lineHeight = ts(14f),
                    maxLines = 1,
                    softWrap = false,
                    style = Tight,
                )
                if (small.isNotEmpty()) {
                    Text(
                        text = small,
                        color = COL_LABEL,
                        fontSize = ts(8.5f),
                        lineHeight = ts(9f),
                        maxLines = 1,
                        softWrap = false,
                        style = Tight,
                    )
                }
            }
        }
        Spacer(Modifier.height(u * 6))
        Text(
            text = label,
            color = COL_LABEL,
            fontFamily = Poppins,
            fontWeight = FontWeight.SemiBold,
            fontSize = ts(9f),
            lineHeight = ts(9f),
            letterSpacing = 0.14.em,
            maxLines = 1,
            style = Tight,
        )
    }
}

private fun Modifier.cardBackground(accent: Color): Modifier = drawBehind {
    drawRect(
        Brush.verticalGradient(
            0f to CARD_BASE,
            1f to Color(0xFF05040D),
        ),
    )
    drawRect(
        Brush.radialGradient(
            0f to accent.copy(alpha = 0.14f),
            0.62f to Color.Transparent,
            center = Offset(0f, size.height),
            radius = size.width * 0.6f,
        ),
    )
    drawRect(
        Brush.radialGradient(
            0f to accent.copy(alpha = 0.1f),
            0.62f to Color.Transparent,
            center = Offset(size.width, size.height),
            radius = size.width * 0.45f,
        ),
    )
}

private fun DrawScope.drawGauge(
    progress: Float,
    radius: Float,
    stroke: Float,
    color: Color,
    track: Color,
) {
    val topLeft = Offset(center.x - radius, center.y - radius)
    val arc = Size(radius * 2, radius * 2)
    drawCircle(track, radius, style = Stroke(stroke))
    if (progress <= 0f) return
    val sweep = 360f * progress.coerceAtMost(1f)
    drawArc(
        color.copy(alpha = 0.25f), -90f, sweep, false, topLeft, arc,
        style = Stroke(stroke * 2.6f, cap = StrokeCap.Round),
    )
    drawArc(
        color, -90f, sweep, false, topLeft, arc,
        style = Stroke(stroke, cap = StrokeCap.Round),
    )
}

private fun ratio(used: Float, total: Float): Float =
    if (total <= 0f) 0f else (used / total).coerceIn(0f, 1f)
