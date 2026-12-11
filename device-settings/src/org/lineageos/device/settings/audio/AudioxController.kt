/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.audio

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.database.ContentObserver
import android.hardware.display.DisplayManager
import android.media.AudioAttributes
import android.media.AudioDeviceAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.Spatializer
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.Surface
import androidx.preference.PreferenceManager
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.lineageos.device.settings.R

enum class AudioxMode(val category: Int, val title: Int, val summary: Int) {
    SMART(0, R.string.sound_effects_mode_smart, R.string.sound_effects_mode_smart_summary),
    IMMERSIVE(4, R.string.sound_effects_mode_immersive, R.string.sound_effects_mode_immersive_summary),
    FIDELITY(5, R.string.sound_effects_mode_fidelity, R.string.sound_effects_mode_fidelity_summary),
    GAME(3, R.string.sound_effects_mode_game, R.string.sound_effects_mode_game_summary),
    CUSTOM(6, R.string.sound_effects_mode_custom, R.string.sound_effects_mode_custom_summary);

    companion object {
        fun of(category: Int) = entries.firstOrNull { it.category == category } ?: SMART
    }
}

enum class AudioxScene(val id: Int, val title: Int) {
    AUTO(-1, R.string.sound_effects_scene_auto),
    STANDARD(AudioxApps.PROFILE_COMMON, R.string.sound_effects_scene_standard),
    VIDEO(AudioxApps.PROFILE_MOVIE, R.string.sound_effects_scene_video),
    MUSIC(AudioxApps.PROFILE_MUSIC, R.string.sound_effects_scene_music),
    GAMING(AudioxApps.PROFILE_GAME1, R.string.sound_effects_scene_gaming),
    VOICE(AudioxApps.PROFILE_VOICE, R.string.sound_effects_scene_voice),
    SHORT_VIDEO(AudioxApps.PROFILE_SHORT_VIDEO, R.string.sound_effects_scene_short_video);

    companion object {
        fun of(id: Int) = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class AudioxPreset(val type: Int, val title: Int, val gains: IntArray) {
    POP(1, R.string.sound_effects_preset_pop, intArrayOf(2, 3, 1, -1, 1, 2, 3, 2, 1, 1)),
    ROCK(2, R.string.sound_effects_preset_rock, intArrayOf(3, 4, 2, -2, 0, 3, 4, 2, 1, 0)),
    ELECTRONIC(3, R.string.sound_effects_preset_electronic, intArrayOf(5, 5, 3, 0, 1, 2, 3, 4, 3, 2)),
    CLASSICAL(4, R.string.sound_effects_preset_classical, intArrayOf(1, 1, 0, -1, 0, 2, 3, 2, 0, 1)),
    VOCAL(5, R.string.sound_effects_preset_vocal, intArrayOf(-3, -2, -1, 2, 3, 4, 5, 3, 2, 1)),
    BASS(6, R.string.sound_effects_preset_bass, intArrayOf(6, 5, 5, 3, 1, 0, 0, 0, 0, 0)),
    TREBLE(7, R.string.sound_effects_preset_treble, intArrayOf(0, 0, 0, 0, 1, 2, 4, 5, 6, 5)),
    CUSTOM(0, R.string.sound_effects_preset_custom, IntArray(10));

    companion object {
        fun of(type: Int) = entries.firstOrNull { it.type == type } ?: CUSTOM
    }
}

data class AudioxState(
    val available: Boolean,
    val enabled: Boolean,
    val mode: AudioxMode,
    val headphones: Boolean,
    val preset: AudioxPreset,
    val gains: IntArray,
    val profile: Int,
    val app: String?,
    val blockedBy: String?,
    val dolby: Boolean,
    val scene: AudioxScene,
    val speakerBoost: Boolean,
    val spatial: Boolean,
)

class AudioxController private constructor(private val context: Context) {

    private val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val apps by lazy { AudioxApps.load(context) }
    private val speaker = AudioDeviceAttributes(
        AudioDeviceAttributes.ROLE_OUTPUT,
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
        "",
    )

    val available: Boolean = AudioxEffect.isAvailable()

    private var effect: AudioxEffect? = null
    private var started = false
    private var playing: List<String> = emptyList()
    private var pending: List<String> = emptyList()
    private var hint = AudioxApps.PROFILE_COMMON
    private var pendingHint = AudioxApps.PROFILE_COMMON
    private var players = 0
    private var rotation = Surface.ROTATION_0
    private var rotationSent = -1
    private var reverseSent = false
    private var btType = -1
    private var btTypeSent = -1
    private val spatialSent = HashMap<Int, Int>()

    private val _state = MutableStateFlow(
        AudioxState(
            available = available,
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            mode = AudioxMode.of(prefs.getInt(KEY_MODE, AudioxMode.SMART.category)),
            headphones = false,
            preset = preset(false),
            gains = gains(false),
            profile = AudioxApps.PROFILE_COMMON,
            app = null,
            blockedBy = null,
            dolby = dolbyOn(),
            scene = AudioxScene.of(prefs.getInt(KEY_SCENE, AudioxScene.AUTO.id)),
            speakerBoost = prefs.getBoolean(KEY_BOOST, false),
            spatial = isSpeakerSpatialEnabled(),
        )
    )
    val state: StateFlow<AudioxState> = _state.asStateFlow()

    fun start() {
        if (started || !available) return
        started = true
        context.contentResolver.registerContentObserver(
            Settings.Secure.getUriFor(DOLBY_ON),
            false,
            dolbyObserver,
        )
        _state.value = _state.value.copy(dolby = dolbyOn())
        rotation = currentRotation()
        updateOutput(null)
        recreate()
        audioManager.registerAudioPlaybackCallback(playbackCallback, handler)
        audioManager.addOnDevicesForAttributesChangedListener(MEDIA, context.mainExecutor, devicesListener)
        audioManager.setAudioServerStateCallback(context.mainExecutor, serverCallback)
        displayManager.registerDisplayListener(displayListener, handler)
        context.registerReceiver(
            volumeReceiver,
            IntentFilter(AudioManager.VOLUME_CHANGED_ACTION),
            Context.RECEIVER_NOT_EXPORTED,
        )
        onPlayback(audioManager.activePlaybackConfigurations, now = true)
        detect(userTriggered = true)
    }

    fun refresh() {
        if (!started) return
        updateOutput(null)
        _state.value = _state.value.copy(spatial = isSpeakerSpatialEnabled(), dolby = dolbyOn())
        push()
    }

    fun setEnabled(enabled: Boolean) {
        if (enabled && _state.value.spatial && !_state.value.headphones) {
            applySpatial(false)
        }
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _state.value = _state.value.copy(enabled = enabled, spatial = isSpeakerSpatialEnabled())
        if (enabled && _state.value.dolby) {
            context.sendBroadcastAsUser(
                Intent(ACTION_DOLBY_OFF).setPackage(DOLBY_PACKAGE),
                UserHandle.SYSTEM,
            )
        }
        push()
    }

    fun setMode(mode: AudioxMode) {
        prefs.edit().putInt(KEY_MODE, mode.category).apply()
        _state.value = _state.value.copy(mode = mode)
        detect(userTriggered = true)
    }

    fun setScene(scene: AudioxScene) {
        prefs.edit().putInt(KEY_SCENE, scene.id).apply()
        _state.value = _state.value.copy(scene = scene)
        detect(userTriggered = true)
    }

    fun setSpeakerBoost(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BOOST, enabled).apply()
        _state.value = _state.value.copy(speakerBoost = enabled)
        push()
    }

    fun setPreset(preset: AudioxPreset) {
        val s = _state.value
        prefs.edit().putInt(presetKey(s.headphones), preset.type).apply()
        _state.value = s.copy(preset = preset, gains = gains(s.headphones))
        pushEq()
    }

    fun setBand(band: Int, db: Int) {
        val s = _state.value
        val value = db.coerceIn(-EQ_RANGE_DB, EQ_RANGE_DB)
        if (s.preset == AudioxPreset.CUSTOM && s.gains[band] == value) return
        val gains = s.gains.copyOf().also { it[band] = value }
        saveCustom(s.headphones, gains)
        _state.value = s.copy(preset = AudioxPreset.CUSTOM, gains = gains)
        pushEq()
    }

    fun resetCustom() {
        val s = _state.value
        val gains = IntArray(BANDS)
        saveCustom(s.headphones, gains)
        _state.value = s.copy(preset = AudioxPreset.CUSTOM, gains = gains)
        pushEq()
    }

    fun isSpeakerSpatialAvailable(): Boolean = try {
        audioManager.spatializer.isAvailableForDevice(speaker)
    } catch (e: RuntimeException) {
        false
    }

    fun isSpeakerSpatialEnabled(): Boolean = try {
        audioManager.spatializer.compatibleAudioDevices.contains(speaker)
    } catch (e: RuntimeException) {
        false
    }

    fun setSpeakerSpatialEnabled(enabled: Boolean) {
        applySpatial(enabled)
        _state.value = _state.value.copy(spatial = isSpeakerSpatialEnabled())
        push()
    }

    private fun applySpatial(enabled: Boolean) {
        val spatializer = audioManager.spatializer
        try {
            if (enabled) {
                spatializer.addCompatibleAudioDevice(speaker)
            } else {
                spatializer.removeCompatibleAudioDevice(speaker)
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Failed to switch spatial audio on the speaker", e)
        }
    }

    private fun presetKey(headphones: Boolean) = if (headphones) KEY_PRESET_HP else KEY_PRESET_SPK

    private fun eqKey(headphones: Boolean) = if (headphones) KEY_EQ_HP else KEY_EQ_SPK

    private fun preset(headphones: Boolean) =
        AudioxPreset.of(prefs.getInt(presetKey(headphones), AudioxPreset.CUSTOM.type))

    private fun custom(headphones: Boolean): IntArray =
        prefs.getString(eqKey(headphones), null)
            ?.split(',')
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.takeIf { it.size == BANDS }
            ?.toIntArray()
            ?: IntArray(BANDS)

    private fun gains(headphones: Boolean): IntArray {
        val preset = preset(headphones)
        return if (preset == AudioxPreset.CUSTOM) custom(headphones) else preset.gains.copyOf()
    }

    private fun saveCustom(headphones: Boolean, gains: IntArray) {
        prefs.edit()
            .putString(eqKey(headphones), gains.joinToString(","))
            .putInt(presetKey(headphones), AudioxPreset.CUSTOM.type)
            .apply()
    }

    private fun recreate() {
        effect?.release()
        effect = null
        reverseSent = false
        rotationSent = -1
        btTypeSent = -1
        effect = try {
            AudioxEffect(PRIORITY)
        } catch (e: RuntimeException) {
            Log.e(TAG, "Failed to create AudioX", e)
            handler.postDelayed({
                if (effect == null) {
                    recreate()
                    push()
                }
            }, RETRY_MS)
            null
        }
        if (effect != null) sendVolumeCurve()
    }

    private fun effect(): AudioxEffect? {
        effect?.let { if (hasControl(it)) return it }
        recreate()
        return effect?.takeIf { hasControl(it) }
    }

    private fun dolbyOn() = Settings.Secure.getInt(context.contentResolver, DOLBY_ON, 0) == 1

    private fun hasControl(effect: AudioxEffect) = try {
        effect.hasControl()
    } catch (e: IllegalStateException) {
        false
    }

    private fun volumeIndex(): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val index = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (max <= 0) return 0
        if (max > 100) return index / 10
        return (index * CURVE_STEPS / max.toFloat()).roundToInt().coerceIn(0, CURVE_STEPS)
    }

    private fun sendVolumeCurve() {
        val e = effect ?: return
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (max <= 0) return
        try {
            val index = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val db = audioManager.getStreamVolumeDb(
                AudioManager.STREAM_MUSIC, index, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            )
            if (db.isFinite()) e.setAttenuateDb(db)
            e.setAllAttenuateDb(*FloatArray(CURVE_STEPS) { step ->
                val stepIndex = ((step + 1) * max / CURVE_STEPS.toFloat()).roundToInt().coerceIn(1, max)
                audioManager.getStreamVolumeDb(
                    AudioManager.STREAM_MUSIC, stepIndex, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
                )
            })
        } catch (ex: RuntimeException) {
            Log.w(TAG, "Failed to send the volume curve", ex)
        }
    }

    private fun q22(gains: IntArray) = IntArray(gains.size) { gains[it] * Q22 }

    private fun internalProfile(profile: Int) = when (profile) {
        AudioxApps.PROFILE_MOVIE -> 2
        AudioxApps.PROFILE_MUSIC -> 1
        AudioxApps.PROFILE_GAME1 -> 3
        AudioxApps.PROFILE_GAME2 -> 4
        AudioxApps.PROFILE_VOICE -> 5
        AudioxApps.PROFILE_SHORT_VIDEO -> 7
        AudioxApps.PROFILE_MOVIE_PORTRAIT -> 8
        else -> 6
    }

    private fun detect(userTriggered: Boolean) {
        val s = _state.value
        val list = playing
        if (list.isEmpty() && !userTriggered) {
            if (s.blockedBy != null) {
                _state.value = s.copy(blockedBy = null)
                push()
            }
            return
        }
        var (profile, app) = if (s.scene != AudioxScene.AUTO) {
            lockedScene(s.scene, list, s.headphones)
        } else when (s.mode) {
            AudioxMode.SMART -> smart(list)
            AudioxMode.IMMERSIVE -> apps.immersive(list, s.headphones, isLandscape())
            AudioxMode.FIDELITY -> AudioxApps.PROFILE_MUSIC to null
            AudioxMode.GAME -> apps.game(list)
            AudioxMode.CUSTOM -> AudioxApps.PROFILE_COMMON to null
        }
        if (!userTriggered && list.size > 1 && s.scene == AudioxScene.AUTO && s.mode == AudioxMode.SMART) {
            profile = s.profile
            app = s.app
        }
        _state.value = s.copy(profile = profile, app = app, blockedBy = apps.blocking(list))
        push()
    }

    private fun lockedScene(
        scene: AudioxScene,
        list: List<String>,
        headphones: Boolean,
    ): Pair<Int, String?> = when (scene) {
        AudioxScene.AUTO -> AudioxApps.PROFILE_COMMON to null
        AudioxScene.STANDARD -> AudioxApps.PROFILE_COMMON to null
        AudioxScene.VIDEO -> {
            val profile = if (headphones || isLandscape()) {
                AudioxApps.PROFILE_MOVIE
            } else {
                AudioxApps.PROFILE_MOVIE_PORTRAIT
            }
            profile to null
        }
        AudioxScene.MUSIC -> AudioxApps.PROFILE_MUSIC to null
        AudioxScene.GAMING -> apps.game(list)
        AudioxScene.VOICE -> AudioxApps.PROFILE_VOICE to null
        AudioxScene.SHORT_VIDEO -> AudioxApps.PROFILE_SHORT_VIDEO to null
    }

    private fun smart(list: List<String>): Pair<Int, String?> {
        val (profile, app) = apps.smart(list)
        return if (profile == AudioxApps.PROFILE_COMMON) hint to app else profile to app
    }

    private fun hintFor(configs: List<AudioPlaybackConfiguration>): Int {
        val profiles = configs.map {
            val a = it.audioAttributes
            when {
                a.contentType == AudioAttributes.CONTENT_TYPE_MUSIC -> AudioxApps.PROFILE_MUSIC
                a.contentType == AudioAttributes.CONTENT_TYPE_SPEECH -> AudioxApps.PROFILE_VOICE
                a.contentType == AudioAttributes.CONTENT_TYPE_MOVIE -> AudioxApps.PROFILE_MOVIE
                a.usage == AudioAttributes.USAGE_GAME -> AudioxApps.PROFILE_GAME1
                else -> AudioxApps.PROFILE_COMMON
            }
        }
        return HINT_ORDER.firstOrNull { it in profiles } ?: AudioxApps.PROFILE_COMMON
    }

    private fun push() {
        val s = _state.value
        val e = effect() ?: return
        val spatialBlocks = s.spatial && !s.headphones
        val on = !s.dolby && !spatialBlocks && s.blockedBy == null && (!s.headphones || s.enabled)
        try {
            if (on && !s.headphones) e.setVolumeIndex(volumeIndex())
            e.setEnabled(on)
            e.setSoundXEnhance(on && !s.headphones && s.speakerBoost)
            if (on) {
                e.setProfile(internalProfile(s.profile))
                sendEq(e, s)
            }
            if (!s.headphones) sendRotation(e)
            sendBtType(e)
        } catch (ex: RuntimeException) {
            Log.w(TAG, "Failed to apply AudioX", ex)
        }
        pushSpatializer()
    }

    private fun pushEq() {
        val s = _state.value
        if (s.mode != AudioxMode.CUSTOM) return
        val e = effect() ?: return
        try {
            sendEq(e, s)
        } catch (ex: RuntimeException) {
            Log.w(TAG, "Failed to send the equalizer", ex)
        }
    }

    private fun sendEq(e: AudioxEffect, s: AudioxState) {
        if (s.mode == AudioxMode.CUSTOM) {
            e.setEqGains(volumeIndex(), q22(s.gains))
            e.setEqEnabled(true)
        } else {
            e.setEqEnabled(false)
        }
    }

    private fun sendRotation(e: AudioxEffect) {
        if (!reverseSent) {
            e.setReverseChannel(true)
            reverseSent = true
        }
        if (rotation != rotationSent) {
            e.setRotation(rotation)
            rotationSent = rotation
        }
    }

    private fun sendBtType(e: AudioxEffect) {
        if (btType < 0 || btType == btTypeSent) return
        e.setBtType(btType)
        btTypeSent = btType
    }

    private fun pushSpatializer() {
        val spatializer = audioManager.spatializer
        if (!spatializer.isAvailable || !spatializer.isEnabled) {
            spatialSent.clear()
            return
        }
        val profile = smart(playing).first.let {
            if (it == AudioxApps.PROFILE_SHORT_VIDEO) AudioxApps.PROFILE_GAME2 else it
        }
        putSpatial(spatializer, KEY_PROFILE, profile.coerceIn(0, 5))
        putSpatial(spatializer, KEY_VOLUME_INDEX, volumeIndex())
        putSpatial(spatializer, KEY_ROTATION, rotation)
        putSpatial(spatializer, KEY_REVERSE_CHANNEL, 1)
        if (btType >= 0) putSpatial(spatializer, KEY_BT_TYPE, btType)
    }

    private fun putSpatial(spatializer: Spatializer, key: Int, value: Int) {
        if (spatialSent[key] == value) return
        try {
            spatializer.setEffectParameter(
                key,
                ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array(),
            )
            spatialSent[key] = value
        } catch (e: RuntimeException) {
            Log.w(TAG, "Failed to send $key to the spatializer", e)
        }
    }

    private fun updateOutput(devices: List<AudioDeviceAttributes>?) {
        val list = devices ?: try {
            audioManager.getDevicesForAttributes(MEDIA)
        } catch (e: RuntimeException) {
            emptyList()
        }
        val device = list.firstOrNull()
        val headphones = device != null && device.type in HEADPHONE_TYPES
        btType = when {
            device == null || device.type !in BLUETOOTH_TYPES -> -1
            device.name.contains(BUDS_PRO) -> 0
            else -> 1
        }
        val s = _state.value
        if (headphones != s.headphones) {
            _state.value = s.copy(
                headphones = headphones,
                preset = preset(headphones),
                gains = gains(headphones),
            )
        }
    }

    private fun packagesFor(config: AudioPlaybackConfiguration): List<String> {
        val uid = config.clientUid
        if (uid < 0) return emptyList()
        val packages = context.packageManager.getPackagesForUid(uid) ?: return emptyList()
        if (packages.size == 1) return listOf(packages[0])
        val pid = config.clientPid
        val process = context.getSystemService(ActivityManager::class.java)
            ?.runningAppProcesses
            ?.firstOrNull { it.pid == pid }
            ?.processName
        return listOfNotNull(process)
    }

    private fun onPlayback(configs: List<AudioPlaybackConfiguration>, now: Boolean) {
        val active = configs.filter {
            val a = it.audioAttributes
            it.isActive && a.volumeControlStream == AudioManager.STREAM_MUSIC &&
                (a.usage == AudioAttributes.USAGE_UNKNOWN ||
                    a.usage == AudioAttributes.USAGE_MEDIA ||
                    a.usage == AudioAttributes.USAGE_GAME)
        }
        val list = active.flatMap { packagesFor(it) }.distinct().filterNot { apps.isFast(it) }
        val newHint = hintFor(active)
        val dropped = active.size < players
        players = active.size
        if (list == pending && newHint == pendingHint) return
        pending = list
        pendingHint = newHint
        handler.removeCallbacks(detectRunnable)
        if (now) {
            playing = list
            hint = newHint
        } else {
            handler.postDelayed(detectRunnable, if (dropped) DROP_DELAY_MS else 0L)
        }
    }

    private val detectRunnable = Runnable {
        if (pending != playing || pendingHint != hint) {
            playing = pending
            hint = pendingHint
            detect(userTriggered = false)
        }
    }

    private fun currentRotation() =
        displayManager.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0

    private fun isLandscape() = rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270

    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) {
            onPlayback(configs, now = false)
        }
    }

    private val devicesListener =
        AudioManager.OnDevicesForAttributesChangedListener { _, devices ->
            updateOutput(devices)
            if (audioManager.isMusicActive) detect(userTriggered = false) else push()
        }

    private val serverCallback = object : AudioManager.AudioServerStateCallback() {
        override fun onAudioServerUp() {
            spatialSent.clear()
            recreate()
            detect(userTriggered = true)
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {}

        override fun onDisplayRemoved(displayId: Int) {}

        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) return
            val current = currentRotation()
            if (current == rotation) return
            rotation = current
            if (!_state.value.headphones) {
                effect()?.let {
                    try {
                        sendRotation(it)
                    } catch (e: RuntimeException) {
                        Log.w(TAG, "Failed to send the rotation", e)
                    }
                }
            }
            detect(userTriggered = false)
            pushSpatializer()
        }
    }

    private val dolbyObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            val dolby = dolbyOn()
            if (dolby == _state.value.dolby) return
            _state.value = _state.value.copy(dolby = dolby)
            push()
        }
    }

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getIntExtra(AudioManager.EXTRA_VOLUME_STREAM_TYPE, -1) !=
                AudioManager.STREAM_MUSIC
            ) return
            if (intent.getIntExtra(AudioManager.EXTRA_VOLUME_STREAM_VALUE, -1) ==
                intent.getIntExtra(AudioManager.EXTRA_PREV_VOLUME_STREAM_VALUE, -1)
            ) return
            val s = _state.value
            val e = effect() ?: return
            try {
                if (!s.headphones) e.setVolumeIndex(volumeIndex())
                if (s.mode == AudioxMode.CUSTOM) e.setEqGains(volumeIndex(), q22(s.gains))
            } catch (ex: RuntimeException) {
                Log.w(TAG, "Failed to send the volume", ex)
            }
            pushSpatializer()
        }
    }

    companion object {
        private const val TAG = "AudioxController"

        const val EQ_RANGE_DB = 6
        const val BANDS = 10

        private const val PRIORITY = 100
        private const val RETRY_MS = 3000L
        private const val DROP_DELAY_MS = 1000L
        private const val CURVE_STEPS = 16
        private const val Q22 = 4194304
        private const val BUDS_PRO = "OnePlus Buds Pro"

        // Dolby Atmos (LunarisDolby) mirrors its switch here; AudioX stays off while it's on.
        private const val DOLBY_ON = "rr_dolby_on"
        private const val DOLBY_PACKAGE = "org.lunaris.dolby"
        private const val ACTION_DOLBY_OFF = "org.lunaris.dolby.action.TURN_OFF"

        private val HINT_ORDER = listOf(
            AudioxApps.PROFILE_MUSIC,
            AudioxApps.PROFILE_VOICE,
            AudioxApps.PROFILE_MOVIE,
            AudioxApps.PROFILE_GAME1,
        )

        private const val KEY_ENABLED = "audiox_enabled"
        private const val KEY_MODE = "audiox_mode"
        private const val KEY_PRESET_HP = "audiox_preset_hp"
        private const val KEY_PRESET_SPK = "audiox_preset_spk"
        private const val KEY_EQ_HP = "audiox_eq_hp"
        private const val KEY_EQ_SPK = "audiox_eq_spk"
        private const val KEY_SCENE = "audiox_scene"
        private const val KEY_BOOST = "audiox_speaker_boost"

        private const val KEY_PROFILE = 268501179
        private const val KEY_VOLUME_INDEX = 268501182
        private const val KEY_ROTATION = 268501183
        private const val KEY_BT_TYPE = 268501185
        private const val KEY_REVERSE_CHANNEL = 268501188

        private val MEDIA = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()

        private val BLUETOOTH_TYPES = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_BROADCAST,
        )

        private val HEADPHONE_TYPES = BLUETOOTH_TYPES + setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
        )

        @Volatile
        private var instance: AudioxController? = null

        @JvmStatic
        fun getInstance(context: Context): AudioxController =
            instance ?: synchronized(this) {
                instance ?: AudioxController(context.applicationContext).also { instance = it }
            }
    }
}
