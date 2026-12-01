/*
 * SPDX-FileCopyrightText: 2026 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.tiles;

import static com.android.internal.logging.MetricsLogger.VIEW_UNKNOWN;

import android.content.ContentResolver;
import android.content.Intent;
import android.database.ContentObserver;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.view.Display;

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

import java.util.TreeSet;

import javax.inject.Inject;

/** Cycles the screen between Auto and each refresh rate the panel has. */
public class RefreshRateTile extends QSTileImpl<BooleanState> {

    public static final String TILE_SPEC = "refresh_rate";

    private final ContentObserver mObserver;
    private boolean mListening;

    @Inject
    public RefreshRateTile(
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

    private TreeSet<Integer> rates() {
        final TreeSet<Integer> rates = new TreeSet<>();
        final Display display = mContext.getSystemService(DisplayManager.class)
                .getDisplay(Display.DEFAULT_DISPLAY);
        for (Display.Mode mode : display.getSupportedModes()) {
            rates.add(Math.round(mode.getRefreshRate()));
        }
        return rates;
    }

    /** The fixed rate in use, or 0 for Auto. */
    private int fixedRate() {
        final ContentResolver cr = mHost.getUserContext().getContentResolver();
        final float min = Settings.System.getFloat(cr, Settings.System.MIN_REFRESH_RATE, 0f);
        final float peak = Settings.System.getFloat(cr, Settings.System.PEAK_REFRESH_RATE, 0f);
        return min > 0f && Math.round(min) == Math.round(peak) ? Math.round(min) : 0;
    }

    @Override
    public BooleanState newTileState() {
        return new BooleanState();
    }

    @Override
    protected void handleClick(@Nullable Expandable expandable) {
        final TreeSet<Integer> rates = rates();
        final Integer higher = rates.higher(fixedRate());
        final int next = higher == null ? 0 : higher;
        final ContentResolver cr = mHost.getUserContext().getContentResolver();
        Settings.System.putFloat(cr, Settings.System.MIN_REFRESH_RATE, next);
        Settings.System.putFloat(cr, Settings.System.PEAK_REFRESH_RATE,
                next == 0 ? rates.last() : next);
        refreshState();
    }

    @Override
    public Intent getLongClickIntent() {
        return new Intent(Settings.ACTION_DISPLAY_SETTINGS);
    }

    @Override
    protected void handleUpdateState(BooleanState state, Object arg) {
        final int rate = fixedRate();
        state.value = rate > 0;
        state.state = rate > 0 ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE;
        state.icon = maybeLoadResourceIcon(R.drawable.ic_qs_zo_refresh_rate);
        state.label = getTileLabel();
        state.secondaryLabel = rate > 0
                ? mContext.getString(R.string.quick_settings_zo_refresh_rate_value, rate)
                : mContext.getString(R.string.quick_settings_zo_refresh_rate_auto);
        state.contentDescription = state.label + ", " + state.secondaryLabel;
    }

    @Override
    public CharSequence getTileLabel() {
        return mContext.getString(R.string.quick_settings_zo_refresh_rate_label);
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
                    Settings.System.getUriFor(Settings.System.MIN_REFRESH_RATE), false, mObserver);
            cr.registerContentObserver(
                    Settings.System.getUriFor(Settings.System.PEAK_REFRESH_RATE), false, mObserver);
        } else {
            cr.unregisterContentObserver(mObserver);
        }
    }
}
