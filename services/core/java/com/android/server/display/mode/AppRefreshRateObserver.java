/*
 * SPDX-FileCopyrightText: 2026 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.display.mode;

import android.app.ActivityManager;
import android.app.ActivityTaskManager;
import android.app.ActivityTaskManager.RootTaskInfo;
import android.app.TaskStackListener;
import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.RemoteException;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.ArrayMap;
import android.util.Slog;

/**
 * Votes for the refresh rate the user picked for the app in front.
 *
 * <p>Settings.System {@link #SETTING} holds "package=rate" pairs split by commas, for the current
 * user. All state lives on the handler thread.
 */
final class AppRefreshRateObserver {
    private static final String TAG = "AppRefreshRate";
    static final String SETTING = "zeroone_app_refresh_rates";

    private final Context mContext;
    private final Handler mHandler;
    private final VotesStorage mVotesStorage;
    private final ArrayMap<String, Float> mRates = new ArrayMap<>();
    private final Runnable mUpdate = this::update;
    private boolean mFixedRefreshRate;
    private float mVotedRate;

    AppRefreshRateObserver(Context context, Handler handler, VotesStorage votesStorage) {
        mContext = context;
        mHandler = handler;
        mVotesStorage = votesStorage;
    }

    void observe() {
        final ContentObserver observer = new ContentObserver(mHandler) {
            @Override
            public void onChange(boolean selfChange) {
                reload();
            }
        };
        final ContentResolver cr = mContext.getContentResolver();
        for (String setting : new String[] {
                SETTING, Settings.System.MIN_REFRESH_RATE, Settings.System.PEAK_REFRESH_RATE
        }) {
            cr.registerContentObserver(Settings.System.getUriFor(setting),
                    false /* notifyForDescendants */, observer, UserHandle.USER_ALL);
        }
        try {
            ActivityTaskManager.getService().registerTaskStackListener(new TaskStackListener() {
                @Override
                public void onTaskStackChanged() {
                    mHandler.removeCallbacks(mUpdate);
                    mHandler.post(mUpdate);
                }

                @Override
                public void onTaskFocusChanged(int taskId, boolean focused) {
                    onTaskStackChanged();
                }
            });
        } catch (RemoteException e) {
            Slog.w(TAG, "Cannot watch the task stack", e);
        }
        // The rates are per user
        mContext.registerReceiverForAllUsers(new android.content.BroadcastReceiver() {
            @Override
            public void onReceive(Context context, android.content.Intent intent) {
                reload();
            }
        }, new android.content.IntentFilter(android.content.Intent.ACTION_USER_SWITCHED),
                null /* permission */, mHandler);
        mHandler.post(this::reload);
    }

    private void reload() {
        mRates.clear();
        final ContentResolver cr = mContext.getContentResolver();
        final int userId = ActivityManager.getCurrentUser();
        final float minRate = Settings.System.getFloatForUser(
                cr, Settings.System.MIN_REFRESH_RATE, 0f, userId);
        final float peakRate = Settings.System.getFloatForUser(
                cr, Settings.System.PEAK_REFRESH_RATE, 0f, userId);
        mFixedRefreshRate = minRate > 0f && Float.isFinite(minRate) && minRate == peakRate;
        final String value = Settings.System.getStringForUser(cr, SETTING, userId);
        if (value != null) {
            for (String entry : value.split(",")) {
                final int split = entry.indexOf('=');
                if (split <= 0) continue;
                try {
                    final float rate = Float.parseFloat(entry.substring(split + 1));
                    if (rate > 0) mRates.put(entry.substring(0, split), rate);
                } catch (NumberFormatException e) {
                    Slog.w(TAG, "Ignoring " + entry);
                }
            }
        }
        update();
    }

    private void update() {
        final float rate = mFixedRefreshRate || mRates.isEmpty()
                ? 0f : mRates.getOrDefault(focusedPackage(), 0f);
        if (rate == mVotedRate) return;
        mVotedRate = rate;
        mVotesStorage.updateGlobalVote(Vote.PRIORITY_APP_REFRESH_RATE,
                rate > 0 ? Vote.forRenderFrameRates(rate, rate) : null);
    }

    private String focusedPackage() {
        try {
            final RootTaskInfo info = ActivityTaskManager.getService().getFocusedRootTaskInfo();
            if (info != null && info.topActivity != null) {
                return info.topActivity.getPackageName();
            }
        } catch (RemoteException e) {
            Slog.w(TAG, "Cannot read the focused task", e);
        }
        return "";
    }
}
