/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.device.settings.audiox;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

/**
 * Launcher entry for AureON-X. Opens the full AureON-X controls provided by
 * DeviceSettings instead of creating a competing AudioEffect instance.
 */
public class AudioXActivity extends Activity {

    private static final String TAG = "AudioXActivity";

    private static final ComponentName AUDIOX_SCREEN = new ComponentName(
            "org.lineageos.device.settings",
            "org.lineageos.device.settings.audio.SoundEffectsActivity");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent intent = new Intent().setComponent(AUDIOX_SCREEN);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Log.e(TAG, "Unable to open the AureON-X settings screen", e);
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
