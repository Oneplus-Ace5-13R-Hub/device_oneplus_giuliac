/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.device.settings.audio;

import android.media.audiofx.AudioEffect;
import java.util.UUID;

/**
 * Wrapper para el efecto Dolby DAP (Digital Audio Processor) basado en
 * LunarisDolby (packages/apps/LunarisDolby).
 *
 * Permite activar/desactivar el Dolby Volume Leveler (nivelador de volumen
 * de Dolby) enviando el parámetro DsParam.VOLUME_LEVELER_ENABLE (id 103)
 * a través del protocolo CPDP de Dolby.
 */
public class DolbyEffect {

    // UUID del efecto Dolby DAP (idéntico al usado por LunarisDolby)
    private static final UUID EFFECT_TYPE_DAP =
            UUID.fromString("9d4921da-8225-4f29-aefa-39537a04bcaa");

    // Parámetros del protocolo CPDP de Dolby
    private static final int EFFECT_PARAM_CPDP_VALUES = 5;
    private static final int EFFECT_PARAM_SET_PROFILE_PARAMETER = 0x1000000;

    // ID del parámetro VOLUME_LEVELER_ENABLE en Dolby (DsParam)
    private static final int PARAM_VOLUME_LEVELER_ENABLE = 103;

    private AudioEffect effect;
    private boolean available;

    public DolbyEffect(int priority) {
        effect = null;
        available = false;
        try {
            effect = new AudioEffect(EFFECT_TYPE_DAP, EFFECT_TYPE_DAP, priority, 0);
            available = effect.hasControl();
        } catch (IllegalArgumentException | UnsupportedOperationException e) {
            effect = null;
            available = false;
        }
    }

    public boolean isAvailable() {
        return available && effect != null;
    }

    /**
     * Activa o desactiva el Dolby Volume Leveler.
     *
     * @param enabled true para activar el nivelador de volumen, false para desactivar
     * @param profile el perfil de Dolby al que aplicar (por defecto 0)
     * @return true si el comando se envió correctamente
     */
    public boolean setVolumeLeveler(boolean enabled, int profile) {
        if (!isAvailable()) {
            return false;
        }

        try {
            // Construir el buffer según el protocolo de DolbyAudioEffect.setDapParameter:
            // [EFFECT_PARAM_SET_PROFILE_PARAMETER][length+1][profile][param.id][values...]
            int length = 1; // un solo valor (enable/disable)
            byte[] buf = new byte[(length + 4) * 4];

            int idx = 0;
            idx = putIntLE(buf, idx, EFFECT_PARAM_SET_PROFILE_PARAMETER);
            idx = putIntLE(buf, idx, length + 1);
            idx = putIntLE(buf, idx, profile);
            idx = putIntLE(buf, idx, PARAM_VOLUME_LEVELER_ENABLE);
            idx = putIntLE(buf, idx, enabled ? 1 : 0);

            return effect.setParameter(EFFECT_PARAM_CPDP_VALUES, buf) == 0;
        } catch (Exception e) {
            return false;
        }
    }

    public void release() {
        if (effect != null) {
            effect.release();
            effect = null;
        }
    }

    private static int putIntLE(byte[] dst, int index, int value) {
        dst[index++] = (byte) (value & 0xFF);
        dst[index++] = (byte) ((value >>> 8) & 0xFF);
        dst[index++] = (byte) ((value >>> 16) & 0xFF);
        dst[index] = (byte) ((value >>> 24) & 0xFF);
        return index;
    }
}
