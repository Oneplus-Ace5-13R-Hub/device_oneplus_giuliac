/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.haptics

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.preference.PreferenceManager
import java.io.File
import java.io.IOException

object HapticSoundCopies {
    private const val TAG = "HapticSoundCopies"
    private const val KEY_COPIED = "haptic_sounds_copied"
    private const val SOURCE = "/product/etc/haptic_ringtone/output%sHZ/%s"
    private const val FOLDER = "OnePlus/"

    private val ALARMS = setOf(
        "Alarm_clock.ogg",
        "Beep.ogg",
        "Cloudscape.ogg",
        "Dawn.ogg",
        "First_rays.ogg",
        "Forest_morning.ogg",
        "Sunrise.ogg",
        "Waking_city.ogg",
    )

    private class Target(val source: String, val path: String, val pick: (String) -> Boolean)

    private val TARGETS = listOf(
        Target("ringtones", Environment.DIRECTORY_RINGTONES + "/" + FOLDER) { true },
        Target("notifications", Environment.DIRECTORY_NOTIFICATIONS + "/" + FOLDER) { true },
        Target("ringtones", Environment.DIRECTORY_ALARMS + "/" + FOLDER) { it in ALARMS },
    )

    @JvmStatic
    fun sync(context: Context) {
        val hz = HapticSounds.setHz()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val resolver = context.contentResolver
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        if (prefs.getString(KEY_COPIED, null) == hz && TARGETS.all { count(resolver, collection, it.path) > 0 }) {
            return
        }
        var ok = true
        for (path in TARGETS.map { it.path }.distinct()) {
            try {
                resolver.delete(collection, "${MediaStore.MediaColumns.RELATIVE_PATH}=?", arrayOf(path))
            } catch (e: RuntimeException) {
                Log.w(TAG, "Failed to clear $path", e)
            }
        }
        for (target in TARGETS) {
            val files = File(SOURCE.format(hz, target.source)).listFiles()
                ?.filter { it.isFile && target.pick(it.name) }
                ?.sortedBy { it.name }
                ?: continue
            for (file in files) {
                ok = copy(resolver, collection, file, target.path) && ok
            }
        }
        if (ok) prefs.edit().putString(KEY_COPIED, hz).apply()
    }

    private fun count(resolver: ContentResolver, collection: Uri, path: String): Int = try {
        resolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH}=?",
            arrayOf(path),
            null,
        )?.use { it.count } ?: 0
    } catch (e: RuntimeException) {
        0
    }

    private fun copy(resolver: ContentResolver, collection: Uri, file: File, path: String): Boolean {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, "audio/ogg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, path)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = try {
            resolver.insert(collection, values)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Failed to add ${file.name}", e)
            null
        } ?: return false
        return try {
            val out = resolver.openOutputStream(uri) ?: throw IOException("No stream for $uri")
            out.use { stream -> file.inputStream().use { it.copyTo(stream) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to copy ${file.name}", e)
            try {
                resolver.delete(uri, null, null)
            } catch (_: RuntimeException) {
            }
            false
        }
    }
}
