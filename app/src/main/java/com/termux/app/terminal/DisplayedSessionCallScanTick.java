package com.termux.app.terminal;

import android.os.Handler;

import androidx.annotation.NonNull;

import com.termux.app.sessiondefinition.RepeatingMainThreadTick;

import java.util.function.LongSupplier;

public final class DisplayedSessionCallScanTick {

    private final RepeatingMainThreadTick mTick;

    public DisplayedSessionCallScanTick(@NonNull Handler mainThreadHandler,
                                        @NonNull LongSupplier intervalMillisSupplier,
                                        @NonNull Runnable refreshAction,
                                        @NonNull String logTag) {
        mTick = new RepeatingMainThreadTick(
            mainThreadHandler, intervalMillisSupplier, refreshAction, logTag);
    }

    public void start() {
        mTick.startAndRunNow();
    }

    public void stop() {
        mTick.stop();
    }

    public boolean isScheduled() {
        return mTick.isScheduled();
    }
}
