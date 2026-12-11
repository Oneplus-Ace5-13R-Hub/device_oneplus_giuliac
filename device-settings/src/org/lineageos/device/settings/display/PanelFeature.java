/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.device.settings.display;

import android.os.IBinder;
import android.os.Parcel;
import android.os.ServiceManager;
import android.util.Log;

import java.util.List;

/** The stock vendor.oplus.hardware.displaypanelfeature HAL. */
final class PanelFeature {

    private static final String TAG = "PanelFeature";
    private static final String DESCRIPTOR =
            "vendor.oplus.hardware.displaypanelfeature.IDisplayPanelFeature";
    private static final String SERVICE = DESCRIPTOR + "/default";
    private static final int GET_VALUE = IBinder.FIRST_CALL_TRANSACTION;
    private static final int SET_VALUE = IBinder.FIRST_CALL_TRANSACTION + 1;
    private static final int GET_INFO = IBinder.FIRST_CALL_TRANSACTION + 2;

    static final int PANEL_NAME = 70;
    static final int PWM_PULSE = 201;

    private PanelFeature() {}

    static int getValue(int feature) {
        IBinder hal = ServiceManager.checkService(SERVICE);
        if (hal == null) {
            return -1;
        }
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeInt(feature);
            data.writeIntArray(new int[1]);
            hal.transact(GET_VALUE, data, reply, 0);
            reply.readException();
            if (reply.readInt() < 0) {
                return -1;
            }
            int[] values = reply.createIntArray();
            return values != null && values.length > 0 ? values[0] : -1;
        } catch (Exception e) {
            Log.w(TAG, "Failed to read feature " + feature, e);
            return -1;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    static boolean setValue(int feature, int value) {
        IBinder hal = ServiceManager.checkService(SERVICE);
        if (hal == null) {
            return false;
        }
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeInt(feature);
            data.writeIntArray(new int[] {value});
            hal.transact(SET_VALUE, data, reply, 0);
            reply.readException();
            return reply.readInt() >= 0;
        } catch (Exception e) {
            Log.w(TAG, "Failed to set feature " + feature, e);
            return false;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    static List<String> getInfo(int feature) {
        IBinder hal = ServiceManager.checkService(SERVICE);
        if (hal == null) {
            return null;
        }
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeInt(feature);
            hal.transact(GET_INFO, data, reply, 0);
            reply.readException();
            if (reply.readInt() < 0) {
                return null;
            }
            return reply.createStringArrayList();
        } catch (Exception e) {
            Log.w(TAG, "Failed to read info " + feature, e);
            return null;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }
}
