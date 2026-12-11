/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.device.settings;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.KeyEvent;

import androidx.annotation.Keep;

import com.android.internal.os.DeviceKeyHandler;

import org.lineageos.device.settings.pluskey.PlusKeyConfig;
import org.lineageos.device.settings.pluskey.PlusKeyGestures;

@Keep
public class KeyHandler implements DeviceKeyHandler {

    private final PlusKeyGestures mGestures;

    public KeyHandler(Context context) {
        HandlerThread thread = new HandlerThread("PlusKey");
        thread.start();
        mGestures = new PlusKeyGestures(context, new Handler(thread.getLooper()));
    }

    @Override
    public KeyEvent handleKeyEvent(KeyEvent event) {
        if (event.getScanCode() != PlusKeyConfig.SCAN_CODE) {
            return event;
        }
        int action = event.getAction();
        if (event.getRepeatCount() == 0
                && (action == KeyEvent.ACTION_DOWN || action == KeyEvent.ACTION_UP)) {
            mGestures.onKey(action == KeyEvent.ACTION_DOWN);
        }
        return null;
    }
}
