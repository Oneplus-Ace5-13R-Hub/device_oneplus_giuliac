/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.device.settings.refreshrate;

import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.util.Log;

public final class RefreshRateOverlay {

    private static final String TAG = "RefreshRateOverlay";
    private static final String SERVICE = "SurfaceFlinger";
    private static final String DESCRIPTOR = "android.ui.ISurfaceComposer";
    private static final int CODE = 1034;
    private static final int QUERY = 2;

    private RefreshRateOverlay() {}

    public static boolean isShown() {
        IBinder flinger = ServiceManager.getService(SERVICE);
        if (flinger == null) {
            return false;
        }
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeInt(QUERY);
            flinger.transact(CODE, data, reply, 0);
            return reply.readBoolean();
        } catch (RemoteException e) {
            Log.w(TAG, "Failed to query the overlay", e);
            return false;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    public static void setShown(boolean shown) {
        IBinder flinger = ServiceManager.getService(SERVICE);
        if (flinger == null) {
            return;
        }
        Parcel data = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeInt(shown ? 1 : 0);
            flinger.transact(CODE, data, null, 0);
        } catch (RemoteException e) {
            Log.w(TAG, "Failed to set the overlay", e);
        } finally {
            data.recycle();
        }
    }
}
