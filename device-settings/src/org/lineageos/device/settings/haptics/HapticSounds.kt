/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.haptics

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.SystemProperties
import android.util.Log
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import org.lineageos.device.settings.utils.FileUtils

class SoundEnvelope(val durationMs: Long, val audio: FloatArray, val haptic: FloatArray?)

object HapticSounds {
    private const val TAG = "HapticSounds"
    private const val BINS = 96
    private const val NODE_LRA_FREQUENCY = "/sys/class/qcom-haptics/lra_frequency_hz"
    private const val PROP_SET = "persist.sys.haptic_ringtone_hz"

    private val cache = HashMap<Uri, SoundEnvelope>()

    fun motorHz(): Int? = FileUtils.readLineTrimmed(NODE_LRA_FREQUENCY)?.toIntOrNull()

    fun setHz(): String = SystemProperties.get(PROP_SET, "126")

    fun current(context: Context, type: Int): Uri? =
        RingtoneManager.getActualDefaultRingtoneUri(context, type)

    fun title(context: Context, uri: Uri?): String? =
        uri?.let { RingtoneManager.getRingtone(context, it)?.getTitle(context) }

    fun usage(type: Int): Int = when (type) {
        RingtoneManager.TYPE_ALARM -> AudioAttributes.USAGE_ALARM
        RingtoneManager.TYPE_NOTIFICATION -> AudioAttributes.USAGE_NOTIFICATION
        else -> AudioAttributes.USAGE_NOTIFICATION_RINGTONE
    }

    fun envelope(context: Context, uri: Uri): SoundEnvelope? {
        synchronized(cache) { cache[uri]?.let { return it } }
        val env = try {
            decode(context, uri)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read $uri", e)
            null
        } ?: return null
        synchronized(cache) { cache[uri] = env }
        return env
    }

    private fun decode(context: Context, uri: Uri): SoundEnvelope? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)
                    ?.startsWith("audio/") == true
            } ?: return null
            val format = extractor.getTrackFormat(track)
            extractor.selectTrack(track)
            val durationUs = format.getLong(MediaFormat.KEY_DURATION)
            val hapticChannels = if (format.containsKey(MediaFormat.KEY_HAPTIC_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_HAPTIC_CHANNEL_COUNT)
            } else {
                0
            }
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var float = false
            val totalFrames = max(1L, durationUs * rate / 1_000_000)

            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(format, null, null, 0)
            codec.start()

            val audio = FloatArray(BINS)
            val haptic = FloatArray(BINS)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var frame = 0L
            while (true) {
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val n = extractor.readSampleData(codec.getInputBuffer(i)!!, 0)
                        if (n < 0) {
                            codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(i, 0, n, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 10_000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val out = codec.outputFormat
                    channels = out.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    rate = out.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    float = out.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                        out.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    continue
                }
                if (o < 0) continue
                val buffer = codec.getOutputBuffer(o)!!.order(ByteOrder.nativeOrder())
                buffer.position(info.offset)
                buffer.limit(info.offset + info.size)
                val audioChannels = max(1, channels - hapticChannels)
                if (float) {
                    val samples = buffer.asFloatBuffer()
                    val frames = samples.remaining() / channels
                    for (f in 0 until frames) {
                        val bin = ((frame + f) * BINS / totalFrames).toInt().coerceIn(0, BINS - 1)
                        for (c in 0 until channels) {
                            val v = abs(samples.get(f * channels + c))
                            if (c < audioChannels) audio[bin] = max(audio[bin], v)
                            else haptic[bin] = max(haptic[bin], v)
                        }
                    }
                    frame += frames
                } else {
                    val samples = buffer.asShortBuffer()
                    val frames = samples.remaining() / channels
                    for (f in 0 until frames) {
                        val bin = ((frame + f) * BINS / totalFrames).toInt().coerceIn(0, BINS - 1)
                        for (c in 0 until channels) {
                            val v = abs(samples.get(f * channels + c).toInt()) / 32768f
                            if (c < audioChannels) audio[bin] = max(audio[bin], v)
                            else haptic[bin] = max(haptic[bin], v)
                        }
                    }
                    frame += frames
                }
                codec.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
            return SoundEnvelope(
                durationMs = durationUs / 1000,
                audio = normalized(audio),
                haptic = if (hapticChannels > 0) normalized(haptic) else null,
            )
        } finally {
            codec?.let {
                try {
                    it.stop()
                } catch (_: IllegalStateException) {
                }
                it.release()
            }
            extractor.release()
        }
    }

    private fun normalized(values: FloatArray): FloatArray {
        val peak = values.maxOrNull() ?: 0f
        return if (peak > 0f) FloatArray(values.size) { values[it] / peak } else values
    }
}

class SoundPreview(private val context: Context) {
    private var player: MediaPlayer? = null

    val positionMs: Int
        get() = try {
            player?.currentPosition ?: 0
        } catch (_: IllegalStateException) {
            0
        }

    fun play(uri: Uri, usage: Int, onDone: () -> Unit) {
        stop()
        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setHapticChannelsMuted(false)
                    .build()
            )
            mp.setDataSource(context, uri)
            mp.setOnCompletionListener {
                stop()
                onDone()
            }
            mp.prepare()
            mp.start()
            player = mp
        } catch (e: Exception) {
            Log.w("SoundPreview", "Failed to play $uri", e)
            mp.release()
            onDone()
        }
    }

    fun stop() {
        player?.release()
        player = null
    }
}
