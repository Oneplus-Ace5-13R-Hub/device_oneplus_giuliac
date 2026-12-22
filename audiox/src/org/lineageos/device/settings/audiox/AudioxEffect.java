/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.device.settings.audiox;

import android.media.audiofx.AudioEffect;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.UUID;

/**
 * Wrapper del efecto de audio Oplus AudioX. Clase autocontenida (copia adaptada
 * de DeviceSettings) para que la app AudioX sea independiente de DeviceSettings.
 */
public class AudioxEffect extends AudioEffect {

    public static final UUID UUID_AUDIOX = UUID.fromString("41f6c0f4-5d8f-11ec-bf63-0242ac130002");

    private static final int PARAM_PROFILE = 268501179;
    private static final int PARAM_EQ_GAINS = 268501180;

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

    private void setInts(int param, int... values) {
        ByteBuffer b = ByteBuffer.allocate(values.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int v : values) b.putInt(v);
        checkStatus(setParameter(param, b.array()));
    }
}
