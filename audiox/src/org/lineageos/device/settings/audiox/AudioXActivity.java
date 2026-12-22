/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.device.settings.audiox;

import android.app.Activity;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.Toast;

public class AudioXActivity extends Activity {

    private static final int PROFILE_COMMON = 0;
    private static final int PROFILE_MOVIE = 1;
    private static final int PROFILE_MUSIC = 2;
    private static final int PROFILE_GAME1 = 3;

    private Switch mEnabledSwitch;
    private Spinner mModeSpinner;
    private AudioxEffect mEffect;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_audiox);

        if (!AudioxEffect.isAvailable()) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }

        mEnabledSwitch = findViewById(R.id.switch_enabled);
        mModeSpinner = findViewById(R.id.spinner_mode);

        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this, R.array.modes, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        mModeSpinner.setAdapter(adapter);

        boolean enabled = PreferenceManager.getDefaultSharedPreferences(this)
                .getBoolean("audiox_enabled", false);
        mEnabledSwitch.setChecked(enabled);

        mEnabledSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            PreferenceManager.getDefaultSharedPreferences(AudioXActivity.this).edit()
                    .putBoolean("audiox_enabled", isChecked).apply();
            apply(isChecked);
        });

        mModeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                PreferenceManager.getDefaultSharedPreferences(AudioXActivity.this).edit()
                        .putInt("audiox_mode", pos).apply();
                apply(mEnabledSwitch.isChecked());
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        apply(enabled);
    }

    private void apply(boolean enabled) {
        if (!AudioxEffect.isAvailable()) return;
        if (mEffect == null) mEffect = new AudioxEffect(0);

        if (!enabled) {
            mEffect.setProfile(PROFILE_COMMON);
            Toast.makeText(this, R.string.applied, Toast.LENGTH_SHORT).show();
            return;
        }

        int pos = mModeSpinner.getSelectedItemPosition();
        int profile;
        switch (pos) {
            case 1: profile = PROFILE_MOVIE; break;
            case 2: profile = PROFILE_MUSIC; break;
            case 3: profile = PROFILE_GAME1; break;
            default: profile = PROFILE_COMMON; break;
        }
        mEffect.setProfile(profile);
        Toast.makeText(this, R.string.applied, Toast.LENGTH_SHORT).show();
    }
}
