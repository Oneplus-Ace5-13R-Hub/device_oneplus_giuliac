/*
 * Copyright (C) 2018-2024 crDroid Android Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.device.settings;

import java.util.HashMap;
import java.util.Map;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.UserHandle;
import android.provider.Settings;
import androidx.preference.PreferenceManager;

import android.media.AudioManager;

public class Constants {

    /* Debug flag */
    public static final boolean DEBUG = true;

    // Holds <preference_key> -> <proc_node> mapping
    public static final Map<String, String> sBooleanNodePreferenceMap = new HashMap<>();
    public static final Map<String, String> sStringNodePreferenceMap = new HashMap<>();

    /* GameBar */
    public static final String KEY_GAMEBAR_AUTO_APPS = "game_bar_auto_apps";

    /* OnePulse PWM */
    public static final String KEY_ONEPULSE_PWM = "onepulse_pwm";

    /* Bypass Charging */
    public static final String NODE_BYPASS_CHARGING = "/sys/class/oplus_chg/battery/mmi_charging_enable";
    public static final String KEY_BYPASS_CHARGING = "bypass_charging";
    public static final String KEY_BYPASS_CHARGING_TARGET = "bypass_charging_target";
    public static final String KEY_BYPASS_CHARGING_APPS = "bypass_charging_apps";

    public static final int BYPASS_OFF = 0;
    public static final int BYPASS_WAITING = 1;
    public static final int BYPASS_ON = 2;

    public static final int BYPASS_TARGET_MIN = 1;
    public static final int BYPASS_TARGET_MAX = 99;
    public static final int BYPASS_TARGET_DEFAULT = BYPASS_TARGET_MIN;

    /* Fast charging current cap */
    public static final String NODE_FAST_CHARGING = "/sys/class/oplus_chg/battery/cool_down";
    public static final String KEY_FAST_CHARGING = "fast_charging";
    public static final String KEY_NIGHT_CHARGING = "night_charging";

    /** cool_down steps index oplus_spec,cool_down_vooc_curr_ma in the charging
     *  DT (battery current mA, 1-based level):
     *  1=1200, 2=1500, 3=2000, 4=2500, 5=3000, 6=3000.
     *  0 unvotes USER_VOTER entirely: the 80 W (10 V / 8 A) brick class. */
    public static final String COOL_DOWN_UNLIMITED = "0";
    public static final String COOL_DOWN_NIGHT = "2";      // 1500 mA
    public static final String COOL_DOWN_STANDARD = "5";   // 3000 mA

    /** Mirrored to Settings.System for the SystemUI charging HUD, which must not
     *  read oplus_chg itself (platform_app is denied search on that dir). */
    public static final String SETTINGS_CHARGE_HUD_MODE = "device_settings_charge_hud_mode";
    public static final String SETTINGS_CHARGE_BOOST_AVAILABLE =
            "device_settings_charge_boost_available";

    public static final int HUD_MODE_UNLIMITED = 0;
    public static final int HUD_MODE_STANDARD = 1;
    public static final int HUD_MODE_NIGHT = 2;

    /** Sent by SystemUI on long-press inside the charging ring. */
    public static final String ACTION_BOOST_CHARGING =
            "org.lineageos.device.settings.action.BOOST_CHARGING";

    /* HBM */
    public static final String NODE_HBM = "/sys/kernel/oplus_display/hbm_max";
    public static final String KEY_HBM = "hbm_max";

    /** Automatic sunlight boost: drives hbm_max from the light sensor with the
     *  stock hbm_lux_table thresholds (enter 40000 lux, exit 20000 lux). */
    public static final String KEY_SUNLIGHT_BOOST = "sunlight_boost";

    public static final String KEY_SPEAKER_CLEAN_VOLUME = "speaker_clean_volume";
    public static final String KEY_SPEAKER_CLEAN_ROUNDS = "speaker_clean_rounds";

    /** AOD brightness, stock binary levels via OFP: write 0 = high (~50 nits),
     *  1 = low (~10 nits). Default is low, matching ColorOS. */
    public static final String NODE_AOD_LIGHT_MODE =
            "/sys/kernel/oplus_display/aod_light_mode_set";
    public static final String KEY_AOD_HIGH_BRIGHTNESS = "aod_high_brightness";

    public static final String NODE_AOD_LOW_POWER =
            "/sys/kernel/oplus_display/ultra_low_power_aod_mode";
    public static final String KEY_AOD_LOW_POWER = "aod_low_power";

    /** Panel test-TE counter: real DDIC self-refresh rate (LTPO). This panel uses
     *  the software marker, so the node reports without its irq; writing it would
     *  enable an irq the driver never requested. Read by the LTPO page and by the
     *  SurfaceFlinger "Show refresh rate" overlay via
     *  ro.surface_flinger.panel_refresh_rate_node. */
    public static final String NODE_TEST_TE = "/sys/kernel/oplus_display/test_te";

    /** CRTC frame-done counter = SurfaceFlinger composition rate (NOT the panel
     *  self-refresh rate). */
    public static final String NODE_MEASURED_FPS = "/sys/class/drm/sde-crtc-0/measured_fps";

    public static final String NODE_LTPO_MIN_FPS = "/sys/kernel/oplus_display/min_fps";

    public static final String SETTING_KEYGUARD_MAX_REFRESH_RATE = "keyguard_max_refresh_rate";

    /** LTPO (adaptive refresh) master switch: on = dynamic floor,
     *  off = panel pinned to the mode rate (no idle drop). */
    public static final String KEY_LTPO_ENABLED = "ltpo_enabled";

    public static final String KEY_LTPO_FLOOR = "ltpo_floor";

    /** Broadcast sent whenever the LTPO master switch changes, so the QS tile
     *  (LtpoTile) and any other UI stays in sync. Package-scoped, same app. */
    public static final String ACTION_LTPO_STATE_CHANGED =
            "org.lineageos.device.settings.action.LTPO_STATE_CHANGED";

    /** Refresh rate */
    public static final String KEY_REFRESH_RATE_MODE = "refresh_rate_mode";
    /** SharedPreferences key for per-app refresh rate overrides (pipe-separated "pkg:fps|pkg:fps") */
    public static final String KEY_REFRESH_RATE_APPS = "refresh_rate_apps";
    /** 0 = auto: leave the system refresh rate settings untouched */
    public static final int REFRESH_RATE_DEFAULT = 0;
}
