/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.device.settings.audio;

import android.media.audiofx.AudioEffect;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.UUID;

public class AudioxEffect extends AudioEffect {

    public static final UUID UUID_AUDIOX = UUID.fromString("41f6c0f4-5d8f-11ec-bf63-0242ac130002");

    private static final int PARAM_PROFILE = 268501179;
    private static final int PARAM_EQ_GAINS = 268501180;
    private static final int PARAM_VOLUME_INDEX = 268501182;
    private static final int PARAM_ROTATION = 268501183;
    private static final int PARAM_BT_TYPE = 268501185;
    private static final int PARAM_ATTENUATE_DB = 268501186;
    private static final int PARAM_REVERSE_CHANNEL = 268501188;
    private static final int PARAM_SOUNDX_ENHANCE = 268501189;
    private static final int PARAM_ATTENUATE_ALL_DB = 268501192;
    private static final int PARAM_EQ_ENABLE = 268501193;

    public AudioxEffect(int priority) {
        super(UUID_AUDIOX, UUID_AUDIOX, priority, 0);
    }

    public static boolean isAvailable() {
        AudioEffect.Descriptor[] effects = AudioEffect.queryEffects();
        if (effects == null) return false;
        for (AudioEffect.Descriptor d : effects) {
            if (UUID_AUDIOX.equals(d.uuid)) return true;
        }
        return false;
    }

    public void setProfile(int profile) {
        setInts(PARAM_PROFILE, profile);
    }

    public void setEqGains(int index, int[] gains) {
        int[] values = new int[gains.length + 2];
        values[0] = index;
        values[1] = gains.length;
        System.arraycopy(gains, 0, values, 2, gains.length);
        setInts(PARAM_EQ_GAINS, values);
    }

    public void setEqEnabled(boolean enabled) {
        setInts(PARAM_EQ_ENABLE, enabled ? 1 : 0);
    }

    public void setVolumeIndex(int index) {
        setInts(PARAM_VOLUME_INDEX, index);
    }

    public void setRotation(int rotation) {
        setInts(PARAM_ROTATION, rotation);
    }

    public void setBtType(int type) {
        setInts(PARAM_BT_TYPE, type);
    }

    public void setReverseChannel(boolean enabled) {
        setInts(PARAM_REVERSE_CHANNEL, enabled ? 1 : 0);
    }

    public void setSoundXEnhance(boolean enabled) {
        setInts(PARAM_SOUNDX_ENHANCE, enabled ? 1 : 0);
    }

    public void setAttenuateDb(float db) {
        setFloats(PARAM_ATTENUATE_DB, db);
    }

    public void setAllAttenuateDb(float... db) {
        setFloats(PARAM_ATTENUATE_ALL_DB, db);
    }

    private void setInts(int param, int... values) {
        ByteBuffer b = ByteBuffer.allocate(values.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int v : values) b.putInt(v);
        checkStatus(setParameter(param, b.array()));
    }

    private void setFloats(int param, float... values) {
        ByteBuffer b = ByteBuffer.allocate(values.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (float v : values) b.putFloat(v);
        checkStatus(setParameter(param, b.array()));
    }
}
