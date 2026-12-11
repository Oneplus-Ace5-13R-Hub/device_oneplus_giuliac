/*
 * SPDX-FileCopyrightText: 2025 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.display;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.view.Display;

import androidx.preference.PreferenceManager;

import org.lineageos.device.settings.Constants;

import java.util.List;

public class PwmController {
    private static final String TAG = "PwmController";
    // Stock SurfaceFlinger calls OMMDP_PWM_PULSE 1 "DC is off" and 2 "DC is on"
    private static final int PWM_OFF = 1;
    private static final int PWM_ON = 2;
    // and only turns it on up to 120 Hz; the panel has no PWM commands above that
    private static final float PWM_MAX_REFRESH_RATE = 120f;
    // AA601 has mode 1 only
    private static final String PWM_PANEL = "AA577";
    private static PwmController sInstance;
    private final Context mContext;
    private final SharedPreferences mSharedPrefs;
    private final DisplayManager mDisplayManager;
    private final Handler mHandler;
    private volatile Boolean mSupported;
    private boolean mListening;

    private final DisplayManager.DisplayListener mDisplayListener =
            new DisplayManager.DisplayListener() {
        @Override
        public void onDisplayChanged(int displayId) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                apply();
            }
        }

        @Override
        public void onDisplayAdded(int displayId) {
        }

        @Override
        public void onDisplayRemoved(int displayId) {
        }
    };

    private PwmController(Context context) {
        mContext = context.getApplicationContext();
        mSharedPrefs = PreferenceManager.getDefaultSharedPreferences(mContext);
        mDisplayManager = mContext.getSystemService(DisplayManager.class);
        HandlerThread thread = new HandlerThread(TAG);
        thread.start();
        mHandler = new Handler(thread.getLooper());
    }

    public static synchronized PwmController getInstance(Context context) {
        if (sInstance == null) {
            sInstance = new PwmController(context);
        }
        return sInstance;
    }

    public boolean isPwmSupported() {
        if (mSupported == null) {
            List<String> info = PanelFeature.getInfo(PanelFeature.PANEL_NAME);
            if (info != null && !info.isEmpty()) {
                mSupported = info.get(0).startsWith(PWM_PANEL);
                Log.i(TAG, info.get(0) + ": PWM " + (mSupported ? "supported" : "not supported"));
            }
        }
        return Boolean.TRUE.equals(mSupported);
    }

    public boolean isPwmEnabled() {
        return isPwmSupported() && mSharedPrefs.getBoolean(Constants.KEY_ONEPULSE_PWM, false);
    }

    /** Boot: hide the tile on panels without PWM, then follow the display. */
    public void init() {
        if (!isPwmSupported()) {
            if (mSupported != null) {
                hideTile();
            }
            return;
        }
        listen();
        mHandler.post(this::apply);
    }

    public synchronized boolean enablePwm() {
        if (!isPwmSupported()) {
            return false;
        }

        // PWM has priority: tear HBM down fully, then wait out any recent mode change
        // (including a two-tap HBM-off tile → PWM-on that skips the in-line disable).
        HbmController hbmController = HbmController.getInstance(mContext);
        if (hbmController.isHbmEnabled()) {
            Log.i(TAG, "HBM is active, disabling it (PWM has priority)");
            if (!hbmController.disableHbm()) {
                Log.w(TAG, "Failed to disable HBM before enabling PWM");
                return false;
            }
        }

        PanelModeSettle.awaitIfNeeded("before PWM on");
        if (!setMode(targetMode())) {
            return false;
        }
        PanelModeSettle.mark();
        mSharedPrefs.edit().putBoolean(Constants.KEY_ONEPULSE_PWM, true).commit();
        listen();
        return true;
    }

    public synchronized boolean disablePwm() {
        if (!isPwmSupported() || !setMode(PWM_OFF)) {
            return false;
        }
        // Kernel re-applies BL so 1P→DC runs now; mark so a following HBM on waits.
        PanelModeSettle.mark();
        mSharedPrefs.edit().putBoolean(Constants.KEY_ONEPULSE_PWM, false).commit();
        return true;
    }

    private synchronized void apply() {
        Display display = mDisplayManager.getDisplay(Display.DEFAULT_DISPLAY);
        if (!isPwmEnabled() || display == null || display.getState() != Display.STATE_ON) {
            return;
        }
        setMode(targetMode());
    }

    private int targetMode() {
        Display display = mDisplayManager.getDisplay(Display.DEFAULT_DISPLAY);
        return display != null && display.getRefreshRate() > PWM_MAX_REFRESH_RATE + 1
                ? PWM_OFF : PWM_ON;
    }

    /** The kernel refuses a repeated mode, so only write a change, then read it back. */
    private boolean setMode(int mode) {
        if (PanelFeature.getValue(PanelFeature.PWM_PULSE) == mode) {
            return true;
        }
        if (!PanelFeature.setValue(PanelFeature.PWM_PULSE, mode)
                || PanelFeature.getValue(PanelFeature.PWM_PULSE) != mode) {
            Log.w(TAG, "Failed to set PWM mode " + mode);
            return false;
        }
        Log.i(TAG, "PWM mode " + mode);
        return true;
    }

    private synchronized void listen() {
        if (!mListening) {
            mDisplayManager.registerDisplayListener(mDisplayListener, mHandler);
            mListening = true;
        }
    }

    private void hideTile() {
        PackageManager pm = mContext.getPackageManager();
        ComponentName tile = new ComponentName(mContext, PwmTile.class);
        if (pm.getComponentEnabledSetting(tile) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
            pm.setComponentEnabledSetting(tile, PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP);
        }
    }
}
