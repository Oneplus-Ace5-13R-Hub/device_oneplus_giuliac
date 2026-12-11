/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.device.settings.haptics;

import android.os.SystemProperties;

import org.lineageos.device.settings.utils.FileUtils;

public final class HapticRingtones {

    private static final String NODE_LRA_FREQUENCY = "/sys/class/qcom-haptics/lra_frequency_hz";
    private static final String PROP_SET = "persist.sys.haptic_ringtone_hz";

    private HapticRingtones() {}

    public static void sync() {
        String set = setFor(FileUtils.readLineTrimmed(NODE_LRA_FREQUENCY));
        if (!set.equals(SystemProperties.get(PROP_SET))) {
            SystemProperties.set(PROP_SET, set);
        }
    }

    static String setFor(String hz) {
        int f;
        try {
            f = Integer.parseInt(hz);
        } catch (NumberFormatException e) {
            return "126";
        }
        if (f >= 120 && f <= 124) return "122";
        if (f > 124 && f <= 128) return "126";
        if (f > 128 && f <= 131) return "130";
        if (f > 131 && f <= 136) return "134";
        if (f > 136 && f <= 140) return "138";
        return "126";
    }
}
