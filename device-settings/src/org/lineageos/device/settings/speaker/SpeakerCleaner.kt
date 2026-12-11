/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.speaker

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.Log
import org.lineageos.device.settings.R

class SpeakerCleaner(context: Context) {
    private val context = context.applicationContext
    private val audio = this.context.getSystemService(AudioManager::class.java)
    private var player: MediaPlayer? = null
    private var savedVolume = -1
    private var round = 0
    private var rounds = 0
    private var onEnd: ((Boolean) -> Unit)? = null

    private val modeListener = AudioManager.OnModeChangedListener { mode ->
        if (isCall(mode)) finish(false)
    }

    val inCall: Boolean
        get() = isCall(audio.mode)

    fun elapsedMs(): Int {
        val current = player ?: return 0
        return round * ROUND_MS + current.currentPosition.coerceIn(0, ROUND_MS)
    }

    fun start(volumePercent: Int, rounds: Int, onEnd: (Boolean) -> Unit): Boolean {
        stop()
        if (inCall) return false
        val created = MediaPlayer()
        try {
            context.resources.openRawResourceFd(R.raw.speaker_clean).use {
                created.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            created.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                ?.let { created.setPreferredDevice(it) }
            created.prepare()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prepare the cleaning tone", e)
            created.release()
            return false
        }
        this.rounds = rounds
        this.onEnd = onEnd
        round = 0
        created.setOnCompletionListener {
            if (round + 1 < this.rounds) {
                round++
                it.seekTo(0)
                it.start()
            } else {
                finish(true)
            }
        }
        created.setOnErrorListener { _, _, _ ->
            finish(false)
            true
        }
        raiseVolume(volumePercent)
        audio.addOnModeChangedListener(context.mainExecutor, modeListener)
        player = created
        created.start()
        return true
    }

    fun stop() {
        if (player != null) {
            onEnd = null
            finish(false)
        }
    }

    private fun finish(completed: Boolean) {
        val current = player ?: return
        player = null
        audio.removeOnModeChangedListener(modeListener)
        try {
            current.stop()
        } catch (_: IllegalStateException) {
        }
        current.release()
        restoreVolume()
        val callback = onEnd
        onEnd = null
        callback?.invoke(completed)
    }

    private fun raiseVolume(percent: Int) {
        val min = audio.getStreamMinVolume(AudioManager.STREAM_ALARM)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        savedVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM)
        setAlarmVolume(min + (max - min) * percent / 100)
    }

    private fun restoreVolume() {
        if (savedVolume >= 0) {
            setAlarmVolume(savedVolume)
            savedVolume = -1
        }
    }

    private fun setAlarmVolume(index: Int) {
        try {
            audio.setStreamVolume(AudioManager.STREAM_ALARM, index, 0)
        } catch (e: SecurityException) {
            Log.w(TAG, "Could not set the alarm volume", e)
        }
    }

    private fun isCall(mode: Int) =
        mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION

    companion object {
        private const val TAG = "SpeakerCleaner"
        const val ROUND_MS = 19200
        const val DEFAULT_VOLUME = 80
        const val MIN_VOLUME = 50
        const val MAX_ROUNDS = 3
    }
}
