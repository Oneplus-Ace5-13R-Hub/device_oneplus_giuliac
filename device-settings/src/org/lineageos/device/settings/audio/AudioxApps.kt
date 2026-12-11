/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.audio

import android.content.Context
import org.lineageos.device.settings.R
import org.xmlpull.v1.XmlPullParser

class AudioxApps private constructor(private val lists: Map<String, List<String>>) {

    private fun list(tag: String) = lists[tag].orEmpty()

    private val music = list("mMusicListApk")
    private val voice = list("mVoiceListApk")
    private val shortVideo = list("mVideo2ListApk")
    private val video = list("mVideoListApk")
    private val game1 = list("mGame1ListApk")
    private val game2 = list("mGame2ListApk")
    private val blocked = list("mBlackListApk")
    private val allowed = list("mRemitListApk").toSet()
    private val untouched = list("mUseBeforeListApk").toSet()
    private val fast = list("FastAudioEffectList")

    fun isFast(app: String) = fast.any { app.startsWith(it) }

    fun blocking(apps: List<String>): String? =
        apps.firstOrNull { app -> app !in allowed && blocked.any { app.startsWith(it) } }

    fun smart(apps: List<String>): Pair<Int, String?> {
        val candidates = apps.filter { it !in untouched }
        for ((profile, list) in listOf(
            PROFILE_MUSIC to music,
            PROFILE_VOICE to voice,
            PROFILE_SHORT_VIDEO to shortVideo,
            PROFILE_MOVIE to video,
            PROFILE_GAME1 to game1,
            PROFILE_GAME2 to game2,
        )) {
            candidates.firstOrNull { app -> list.any { app.startsWith(it) } }?.let {
                return profile to it
            }
        }
        return PROFILE_COMMON to candidates.firstOrNull()
    }

    fun game(apps: List<String>): Pair<Int, String?> {
        val candidates = apps.filter { it !in untouched }
        candidates.firstOrNull { app -> game2.any { app.startsWith(it) } }?.let {
            return PROFILE_GAME2 to it
        }
        candidates.firstOrNull { app -> game1.any { app.startsWith(it) } }?.let {
            return PROFILE_GAME1 to it
        }
        return PROFILE_GAME1 to null
    }

    fun immersive(apps: List<String>, headphones: Boolean, landscape: Boolean): Pair<Int, String?> {
        val candidates = apps.filter { it !in untouched }
        candidates.firstOrNull { app -> shortVideo.any { app.startsWith(it) } }?.let {
            return PROFILE_SHORT_VIDEO to it
        }
        if (!headphones) {
            candidates.firstOrNull { app -> video.any { app.startsWith(it) } }?.let {
                return (if (landscape) PROFILE_MOVIE else PROFILE_MOVIE_PORTRAIT) to it
            }
        }
        return PROFILE_MOVIE to candidates.firstOrNull()
    }

    companion object {
        const val PROFILE_COMMON = 0
        const val PROFILE_MOVIE = 1
        const val PROFILE_MUSIC = 2
        const val PROFILE_GAME1 = 3
        const val PROFILE_GAME2 = 4
        const val PROFILE_VOICE = 5
        const val PROFILE_SHORT_VIDEO = 11
        const val PROFILE_MOVIE_PORTRAIT = 12

        fun load(context: Context): AudioxApps {
            val lists = HashMap<String, MutableList<String>>()
            context.resources.getXml(R.xml.audiox_apps).use { parser ->
                var tag: String? = null
                while (true) {
                    when (parser.next()) {
                        XmlPullParser.START_TAG -> tag = parser.name
                        XmlPullParser.TEXT -> {
                            val value = parser.text.trim()
                            val key = tag
                            if (key != null && value.isNotEmpty()) {
                                lists.getOrPut(key) { mutableListOf() }.add(value)
                            }
                        }
                        XmlPullParser.END_TAG -> tag = null
                        XmlPullParser.END_DOCUMENT -> break
                    }
                }
            }
            return AudioxApps(lists)
        }
    }
}
