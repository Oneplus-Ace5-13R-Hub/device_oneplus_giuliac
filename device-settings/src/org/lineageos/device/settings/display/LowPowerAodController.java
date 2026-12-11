/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.device.settings.display;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.lineageos.device.settings.Constants;
import org.lineageos.device.settings.utils.FileUtils;

public class LowPowerAodController {
    private static final String TAG = "LowPowerAodController";

    private static LowPowerAodController sInstance;

    private final SharedPreferences mSharedPrefs;

    private LowPowerAodController(Context context) {
        mSharedPrefs = PreferenceManager.getDefaultSharedPreferences(
                context.getApplicationContext());
    }

    public static synchronized LowPowerAodController getInstance(Context context) {
        if (sInstance == null) {
            sInstance = new LowPowerAodController(context);
        }
        return sInstance;
    }

    public boolean isSupported() {
        return FileUtils.isFileWritable(Constants.NODE_AOD_LOW_POWER);
    }

    public boolean isEnabled() {
        return mSharedPrefs.getBoolean(Constants.KEY_AOD_LOW_POWER, false);
    }

    public boolean setEnabled(boolean enabled) {
        mSharedPrefs.edit().putBoolean(Constants.KEY_AOD_LOW_POWER, enabled).commit();
        return apply(enabled);
    }

    public void restore() {
        if (isSupported()) {
            apply(isEnabled());
        }
    }

    private boolean apply(boolean enabled) {
        if (!FileUtils.writeLine(Constants.NODE_AOD_LOW_POWER, enabled ? "1" : "0")) {
            Log.e(TAG, "Failed to set low-power AOD to " + enabled);
            return false;
        }
        return true;
    }
}
