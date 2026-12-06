/*
 * SPDX-FileCopyrightText: 2026 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.tiles;

import static com.android.internal.logging.MetricsLogger.VIEW_UNKNOWN;

import android.content.ContentResolver;
import android.content.Intent;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.provider.Settings;
import android.service.quicksettings.Tile;

import androidx.annotation.Nullable;

import com.android.internal.logging.MetricsLogger;
import com.android.systemui.animation.Expandable;
import com.android.systemui.dagger.qualifiers.Background;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.plugins.ActivityStarter;
import com.android.systemui.plugins.FalsingManager;
import com.android.systemui.plugins.qs.QSTile.BooleanState;
import com.android.systemui.plugins.statusbar.StatusBarStateController;
import com.android.systemui.qs.QSHost;
import com.android.systemui.qs.QsEventLogger;
import com.android.systemui.qs.logging.QSLogger;
import com.android.systemui.qs.tileimpl.QSTileImpl;
import com.android.systemui.res.R;

import javax.inject.Inject;

/** Toggles ZeroOne reverse charging on devices built with IS_DEVICE_SUPPORT_REVERSE_CHARGING. */
public class ReverseChargingTile extends QSTileImpl<BooleanState> {

    public static final String TILE_SPEC = "reverse_charging";

    private static final String PROP_SUPPORTED = "ro.zeroone.reverse_charging.supported";

    private final ContentObserver mObserver;
    private boolean mListening;

    @Inject
    public ReverseChargingTile(
            QSHost host,
            QsEventLogger uiEventLogger,
            @Background Looper backgroundLooper,
            @Main Handler mainHandler,
            FalsingManager falsingManager,
            MetricsLogger metricsLogger,
            StatusBarStateController statusBarStateController,
            ActivityStarter activityStarter,
            QSLogger qsLogger
    ) {
        super(host, uiEventLogger, backgroundLooper, mainHandler, falsingManager, metricsLogger,
                statusBarStateController, activityStarter, qsLogger);
        mObserver = new ContentObserver(mainHandler) {
            @Override
            public void onChange(boolean selfChange) {
                refreshState();
            }
        };
    }

    @Override
    public boolean isAvailable() {
        return SystemProperties.getBoolean(PROP_SUPPORTED, false);
    }

    private boolean isEnabled() {
        final ContentResolver cr = mHost.getUserContext().getContentResolver();
        return Settings.System.getIntForUser(
                cr, Settings.System.ZEROONE_REVERSE_CHARGING_ENABLED, 0,
                UserHandle.USER_CURRENT) == 1;
    }

    @Override
    public BooleanState newTileState() {
        return new BooleanState();
    }

    @Override
    protected void handleClick(@Nullable Expandable expandable) {
        final boolean next = !isEnabled();
        final ContentResolver cr = mHost.getUserContext().getContentResolver();
        Settings.System.putIntForUser(
                cr, Settings.System.ZEROONE_REVERSE_CHARGING_ENABLED, next ? 1 : 0,
                UserHandle.USER_CURRENT);
        refreshState();
    }

    @Override
    public Intent getLongClickIntent() {
        return new Intent(Intent.ACTION_POWER_USAGE_SUMMARY);
    }

    @Override
    protected void handleUpdateState(BooleanState state, Object arg) {
        final boolean enabled = isEnabled();
        state.value = enabled;
        state.state = enabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE;
        state.icon = maybeLoadResourceIcon(R.drawable.ic_qs_powershare);
        state.label = getTileLabel();
        state.secondaryLabel = mContext.getString(enabled
                ? R.string.quick_settings_zo_reverse_charging_on
                : R.string.quick_settings_zo_reverse_charging_off);
        state.contentDescription = state.label + ", " + state.secondaryLabel;
    }

    @Override
    public CharSequence getTileLabel() {
        return mContext.getString(R.string.quick_settings_zo_reverse_charging_label);
    }

    @Override
    public int getMetricsCategory() {
        return VIEW_UNKNOWN;
    }

    @Override
    public void handleSetListening(boolean listening) {
        if (mListening == listening) return;
        mListening = listening;
        final ContentResolver cr = mHost.getUserContext().getContentResolver();
        if (listening) {
            cr.registerContentObserver(
                    Settings.System.getUriFor(Settings.System.ZEROONE_REVERSE_CHARGING_ENABLED),
                    false, mObserver, UserHandle.USER_ALL);
        } else {
            cr.unregisterContentObserver(mObserver);
        }
    }
}
