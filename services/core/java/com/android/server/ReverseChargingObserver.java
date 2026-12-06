/*
 * SPDX-FileCopyrightText: 2026 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server;

import static android.hardware.usb.UsbPortStatus.DATA_ROLE_DEVICE;
import static android.hardware.usb.UsbPortStatus.DATA_ROLE_HOST;
import static android.hardware.usb.UsbPortStatus.POWER_ROLE_SINK;
import static android.hardware.usb.UsbPortStatus.POWER_ROLE_SOURCE;

import android.app.ActivityManager;
import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.hardware.usb.UsbManager;
import android.hardware.usb.UsbPort;
import android.hardware.usb.UsbPortStatus;
import android.os.Handler;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Slog;

import java.io.FileWriter;
import java.io.IOException;
import java.util.List;

/**
 * Applies ZeroOne's reverse charging toggle (Settings.System.ZEROONE_REVERSE_CHARGING_ENABLED)
 * to the device's configured sysfs control node and, for wired reverse charging, dual-role USB-C
 * power direction when a dual-role partner is connected.
 *
 * Devices opt in via IS_DEVICE_SUPPORT_REVERSE_CHARGING := true in their product makefile, which
 * sets ro.zeroone.reverse_charging.supported=true (plus optional type/node/on_value/off_value).
 */
final class ReverseChargingObserver {
    private static final String TAG = "ReverseChargingObserver";

    private static final String PROP_SUPPORTED = "ro.zeroone.reverse_charging.supported";
    private static final String PROP_TYPE = "ro.zeroone.reverse_charging.type";
    private static final String PROP_NODE = "ro.zeroone.reverse_charging.node";
    private static final String PROP_ON_VALUE = "ro.zeroone.reverse_charging.on_value";
    private static final String PROP_OFF_VALUE = "ro.zeroone.reverse_charging.off_value";

    private static final String TYPE_WIRELESS = "wireless";

    private final Context mContext;
    private final Handler mIoHandler;
    private final String mNodePath;
    private final String mOnValue;
    private final String mOffValue;
    private final boolean mIsWired;

    static boolean isSupported() {
        return SystemProperties.getBoolean(PROP_SUPPORTED, false);
    }

    ReverseChargingObserver(Context context) {
        mContext = context;
        mIoHandler = IoThread.getHandler();
        mNodePath = SystemProperties.get(PROP_NODE, "");
        mOnValue = SystemProperties.get(PROP_ON_VALUE, "1");
        mOffValue = SystemProperties.get(PROP_OFF_VALUE, "0");
        final String type = SystemProperties.get(PROP_TYPE, "wired");
        mIsWired = !TYPE_WIRELESS.equalsIgnoreCase(type);
    }

    void start() {
        final ContentResolver cr = mContext.getContentResolver();
        final ContentObserver observer = new ContentObserver(mIoHandler) {
            @Override
            public void onChange(boolean selfChange) {
                apply(isEnabled(), /* updateUsbRole= */ true);
            }
        };
        cr.registerContentObserver(
                Settings.System.getUriFor(Settings.System.ZEROONE_REVERSE_CHARGING_ENABLED),
                false, observer, UserHandle.USER_ALL);

        // Sync hardware gate at boot without forcing a USB role swap on an already attached host.
        mIoHandler.post(() -> apply(isEnabled(), /* updateUsbRole= */ false));
    }

    private boolean isEnabled() {
        return Settings.System.getIntForUser(
                mContext.getContentResolver(),
                Settings.System.ZEROONE_REVERSE_CHARGING_ENABLED,
                0,
                ActivityManager.getCurrentUser()) == 1;
    }

    private void apply(boolean enabled, boolean updateUsbRole) {
        if (!TextUtils.isEmpty(mNodePath)) {
            writeNode(mNodePath, enabled ? mOnValue : mOffValue);
        }
        if (mIsWired && updateUsbRole) {
            updateDualRoleUsbPower(enabled);
        }
    }

    private static void writeNode(String path, String value) {
        try (FileWriter writer = new FileWriter(path)) {
            writer.write(value);
        } catch (IOException | SecurityException e) {
            Slog.w(TAG, "Failed to write '" + value + "' to " + path, e);
        }
    }

    private void updateDualRoleUsbPower(boolean enabled) {
        try {
            final UsbManager usbManager = mContext.getSystemService(UsbManager.class);
            if (usbManager == null) {
                return;
            }
            final List<UsbPort> ports = usbManager.getPorts();
            if (ports == null || ports.isEmpty()) {
                return;
            }
            final int targetPowerRole = enabled ? POWER_ROLE_SOURCE : POWER_ROLE_SINK;
            for (UsbPort port : ports) {
                final UsbPortStatus status = port.getStatus();
                if (status == null || !status.isConnected() || !areAllRolesSupported(status)) {
                    continue;
                }
                if (status.getCurrentPowerRole() != targetPowerRole) {
                    port.setRoles(targetPowerRole, status.getCurrentDataRole());
                }
            }
        } catch (Exception e) {
            Slog.w(TAG, "Failed to update USB power role for reverse charging", e);
        }
    }

    private static boolean areAllRolesSupported(UsbPortStatus status) {
        return status.isRoleCombinationSupported(POWER_ROLE_SINK, DATA_ROLE_DEVICE)
                && status.isRoleCombinationSupported(POWER_ROLE_SINK, DATA_ROLE_HOST)
                && status.isRoleCombinationSupported(POWER_ROLE_SOURCE, DATA_ROLE_DEVICE)
                && status.isRoleCombinationSupported(POWER_ROLE_SOURCE, DATA_ROLE_HOST);
    }
}
