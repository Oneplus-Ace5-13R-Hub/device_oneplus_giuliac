/*
 * SPDX-FileCopyrightText: 2025 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 *
 * Background service that monitors and applies refresh rate changes.
 * Runs only when app override list is not empty.
 * Uses Settings.System MIN/PEAK_REFRESH_RATE for framework integration.
 */

package org.lineageos.device.settings.refreshrate;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.database.ContentObserver;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;
import android.view.Display;

import org.lineageos.device.settings.Constants;
import org.lineageos.device.settings.display.HbmController;
import org.lineageos.device.settings.utils.FileUtils;
import org.lineageos.device.settings.utils.ForegroundAppDetector;

public class RefreshRateMonitorService extends Service {

    private static final String TAG = "RefreshRateMonitorService";
    private static final String MAPS_PACKAGE = "com.google.android.apps.maps";

    private static volatile RefreshRateMonitorService sInstance;

    private RefreshRateController mRefreshRateController;
    private Handler mHandler;
    private ForegroundAppDetector mForegroundDetector;
    private ContentObserver mMinModeObserver;
    private DisplayManager mDisplayManager;
    private DisplayManager.DisplayListener mDisplayListener;
    private Runnable mReapplyLtpoFloor;
    private boolean mAppMonitoringActive = false;

    // "auto" = full dynamic range: let SurfaceFlinger range across 60 to 120 by
    // content while the panel's ADFR self-refresh drops the DDIC to 1 Hz beneath.
    // All rates are one mode group and switch with the seamless timing-switch
    // command. Defining auto explicitly (instead of restoring the user's Android
    // "Smooth display" baseline, which is often 60) is what keeps auto from
    // welding the ceiling to 60Hz.
    private static final float AUTO_MIN_REFRESH_RATE = 60f;
    private static final float AUTO_PEAK_REFRESH_RATE = 120f;

    // ===== Lifecycle =====

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;
        mRefreshRateController = RefreshRateController.getInstance(this);
        mHandler = new Handler();
        mForegroundDetector = ForegroundAppDetector.getInstance(this);
        mReapplyLtpoFloor = this::applyLtpoFloorIfNeeded;
        mMinModeObserver = new ContentObserver(mHandler) {
            @Override
            public void onChange(boolean selfChange) {
                handleStateChanged();
            }
        };
        getContentResolver().registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.MINMODE_ACTIVE),
                false,
                mMinModeObserver
        );

        // A panel mode switch invokes oplus_adfr_status_reset() in the kernel, which
        // restores sa_min_fps to the new mode's ceiling and drops our LTPO floor.
        // Re-apply the floor whenever the framework reports a refresh-rate change.
        mDisplayManager = (DisplayManager) getSystemService(DISPLAY_SERVICE);
        mDisplayListener = new DisplayManager.DisplayListener() {
            @Override
            public void onDisplayAdded(int displayId) {}

            @Override
            public void onDisplayRemoved(int displayId) {}

            @Override
            public void onDisplayChanged(int displayId) {
                if (displayId == Display.DEFAULT_DISPLAY) {
                    applyLtpoFloorIfNeeded();
                }
            }
        };
        if (mDisplayManager != null) {
            mDisplayManager.registerDisplayListener(mDisplayListener, mHandler);
        }
        if (Constants.DEBUG) Log.i(TAG, "Service created");
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mDisplayManager != null && mDisplayListener != null) {
            mDisplayManager.unregisterDisplayListener(mDisplayListener);
        }
        if (mHandler != null && mReapplyLtpoFloor != null) {
            mHandler.removeCallbacks(mReapplyLtpoFloor);
        }
        if (mMinModeObserver != null) {
            getContentResolver().unregisterContentObserver(mMinModeObserver);
            mMinModeObserver = null;
        }
        stopAppMonitoring();
        // Leave the last applied refresh-rate state in place: START_STICKY restarts
        // re-apply it from the controller, and nothing here is ever "stuck low"
        // (fixed pins the mode rate; auto is already the full dynamic range).
        sInstance = null;
        if (Constants.DEBUG) Log.i(TAG, "Service destroyed");
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        mHandler.post(this::handleStateChanged);
        return START_STICKY;
    }

    // ===== Public API =====

    public static void notifyStateChanged(Context context) {
        RefreshRateMonitorService instance = sInstance;
        if (instance == null) {
            // Start service
            Intent serviceIntent = new Intent(context, RefreshRateMonitorService.class);
            try {
                context.startServiceAsUser(serviceIntent, UserHandle.SYSTEM);
                if (Constants.DEBUG) Log.i(TAG, "Service started");
            } catch (Exception e) {
                Log.e(TAG, "Failed to start service", e);
            }
            return;
        }

        if (Constants.DEBUG) Log.i(TAG, "State changed notification received");
        instance.mHandler.post(instance::handleStateChanged);
    }

    // ===== State handling =====

    private void handleStateChanged() {
        RefreshRateController.RefreshRateState state = mRefreshRateController.getState();

        if (Constants.DEBUG) Log.i(TAG, "State: " + state.toString());

        // Determine if we need to monitor
        boolean hasAppOverrides = mRefreshRateController.hasAppOverrides();

        if (!hasAppOverrides) {
            if (Constants.DEBUG) Log.i(TAG, "No app overrides - stopping app monitoring");
            stopAppMonitoring();
            // Still apply global rate even without app overrides, yielding to auto/LTPO
            // while AOD MinMode is active.
            int targetFps = isMinModeActive()
                    ? RefreshRateController.REFRESH_RATE_AUTO
                    : state.globalRefreshRate;
            applyRefreshRate(targetFps);
            return;
        }

        // App override list exists - start monitoring
        if (!mAppMonitoringActive) {
            if (Constants.DEBUG) Log.i(TAG, "Starting app monitoring");
            startAppMonitoring();
            // startAppMonitoring delivers an initial report for the current app
        } else {
            // Monitoring was already active, so no app-change report is coming:
            // apply the (possibly changed) effective rate for the current app now,
            // otherwise a tile/settings change only takes effect on the next app switch
            String pkg = mForegroundDetector.getCurrentForegroundApp();
            int targetFps = getTargetRefreshRate(pkg);
            if (Constants.DEBUG) Log.i(TAG, "Applying effective rate " + targetFps
                    + " for current app " + pkg);
            applyRefreshRate(targetFps);
        }
    }

    private boolean isMinModeActive() {
        return Settings.Global.getInt(
                getContentResolver(), Settings.Global.MINMODE_ACTIVE, 0) == 1;
    }

    private int getTargetRefreshRate(String packageName) {
        if (MAPS_PACKAGE.equals(packageName) && isMinModeActive()) {
            if (Constants.DEBUG) Log.i(TAG, "MinMode active for " + packageName
                    + ", yielding fixed override to auto/LTPO");
            return RefreshRateController.REFRESH_RATE_AUTO;
        }
        return mRefreshRateController.getEffectiveRefreshRate(packageName);
    }

    // ===== App monitoring =====

    private void startAppMonitoring() {
        if (mAppMonitoringActive) {
            if (Constants.DEBUG) Log.w(TAG, "App monitoring already active");
            return;
        }

        mAppMonitoringActive = true;

        mForegroundDetector.startMonitoring("RefreshRate", packageName -> {
            if (Constants.DEBUG) Log.i(TAG, "Foreground app: " + packageName);

            int targetFps = getTargetRefreshRate(packageName);

            if (Constants.DEBUG) {
                String desc = targetFps == 0 ? "auto" : targetFps + " fps";
                Log.i(TAG, "Applying refresh rate: " + desc + " for " + packageName);
            }
            applyRefreshRate(targetFps);
        });

        if (Constants.DEBUG) Log.i(TAG, "App monitoring listener registered");
    }

    private void stopAppMonitoring() {
        if (!mAppMonitoringActive) {
            return;
        }

        mAppMonitoringActive = false;
        mForegroundDetector.stopMonitoring("RefreshRate");
        if (Constants.DEBUG) Log.i(TAG, "App monitoring stopped");
    }

    // ===== Refresh rate application via Settings =====

    private void applyLtpoFloorIfNeeded() {
        if (HbmController.getInstance(this).isHbmEnabled()) {
            return;
        }

        // Screen-off/AOD (non-interactive) must also receive the floor: the kernel
        // only permits sub-idle_off_min_fps (1 Hz) while the panel is OFF/LP1/LP2,
        // and oplus_adfr_status_reset() can happen during the screen-off transition.
        // Toggle OFF always forces 120 Hz so 1 Hz can never be requested.
        final boolean ltpoEnabled = mRefreshRateController.isLtpoEnabled();
        final int ltpoFloor = (ltpoEnabled && isMinModeActive())
                ? RefreshRateController.REFRESH_RATE_AUTO
                : mRefreshRateController.getLtpoFloor();
        final int desired = ltpoFloor <= 0 ? 1 : ltpoFloor;
        final String current = FileUtils.readLineTrimmed(Constants.NODE_LTPO_MIN_FPS);
        if (current != null) {
            try {
                if (Integer.parseInt(current) == desired) {
                    return;
                }
            } catch (NumberFormatException ignored) {
                // Fall through and rewrite the node.
            }
        }
        RefreshRateController.applyLtpoFloor(ltpoFloor);
    }

    private void applyRefreshRate(int fps) {
        // HBM pins the refresh rate to 120Hz to avoid timing-switch flashes; don't
        // fight that pin - overrides re-apply on the next app change after HBM ends
        if (HbmController.getInstance(this).isHbmEnabled()) {
            if (Constants.DEBUG) Log.i(TAG, "HBM active, skipping refresh rate change");
            return;
        }

        // fps == 0 (auto): open SF to the full 60..120 range so it can pick the mode
        // by content. fps > 0 (fixed): lock SF to that single mode (MIN == PEAK).
        final float minRate = (fps == 0) ? AUTO_MIN_REFRESH_RATE : (float) fps;
        final float peakRate = (fps == 0) ? AUTO_PEAK_REFRESH_RATE : (float) fps;

        if (Constants.DEBUG) Log.i(TAG, "Applying MIN/PEAK refresh rate: "
                + minRate + "/" + peakRate + " Hz (fps=" + fps + ")");

        Settings.System.putFloatForUser(
                getContentResolver(),
                Settings.System.MIN_REFRESH_RATE,
                minRate,
                UserHandle.USER_CURRENT
        );

        Settings.System.putFloatForUser(
                getContentResolver(),
                Settings.System.PEAK_REFRESH_RATE,
                peakRate,
                UserHandle.USER_CURRENT
        );

        // Write the ADFR floor only after MIN/PEAK: if the framework switches modes,
        // oplus_adfr_status_reset() overwrites min_fps with the new mode rate. Also
        // schedule a follow-up in case the mode switch completes asynchronously.
        applyLtpoFloorIfNeeded();
        mHandler.removeCallbacks(mReapplyLtpoFloor);
        mHandler.postDelayed(mReapplyLtpoFloor, 500);
    }
}
