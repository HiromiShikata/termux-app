package com.termux.app.sessiondefinition;

import android.os.Handler;

import androidx.annotation.NonNull;

import com.termux.shared.logger.Logger;

import java.util.function.LongSupplier;

public final class RepeatingMainThreadTick {

    private final Handler mMainThreadHandler;
    private final LongSupplier mIntervalMillisSupplier;
    private final Runnable mAction;
    private final String mLogTag;
    private final Runnable mTickRunnable = this::onTick;

    private boolean mScheduled;
    private boolean mStopped = true;

    public RepeatingMainThreadTick(@NonNull Handler mainThreadHandler,
                                   @NonNull LongSupplier intervalMillisSupplier,
                                   @NonNull Runnable action,
                                   @NonNull String logTag) {
        mMainThreadHandler = mainThreadHandler;
        mIntervalMillisSupplier = intervalMillisSupplier;
        mAction = action;
        mLogTag = logTag;
    }

    public void start() {
        mMainThreadHandler.removeCallbacks(mTickRunnable);
        mScheduled = false;
        mStopped = false;
        schedule();
    }

    public void startAndRunNow() {
        start();
        runAction();
    }

    public void stop() {
        mStopped = true;
        mScheduled = false;
        mMainThreadHandler.removeCallbacks(mTickRunnable);
    }

    public boolean isScheduled() {
        return mScheduled;
    }

    private void onTick() {
        mScheduled = false;
        try {
            runAction();
        } finally {
            if (!mStopped) schedule();
        }
    }

    private void runAction() {
        try {
            mAction.run();
        } catch (RuntimeException e) {
            Logger.logStackTraceWithMessage(mLogTag, "Repeating main-thread tick action failed", e);
        }
    }

    private void schedule() {
        long intervalMillis = mIntervalMillisSupplier.getAsLong();
        if (mStopped || intervalMillis <= 0L) return;
        mMainThreadHandler.removeCallbacks(mTickRunnable);
        mScheduled = true;
        mMainThreadHandler.postDelayed(mTickRunnable, intervalMillis);
    }
}
