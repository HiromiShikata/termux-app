package com.termux.app.sessiondefinition;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

public final class SessionReconnectScheduler {

    static final long MILLISECONDS_PER_MINUTE = 60_000L;

    private final RepeatingMainThreadTick mRepeatingMainThreadTick;

    private int mIntervalMinutes;
    private boolean mRunning;

    public SessionReconnectScheduler(@NonNull Runnable reconnectAction) {
        this(new Handler(Looper.getMainLooper()), reconnectAction);
    }

    public SessionReconnectScheduler(@NonNull Handler mainThreadHandler, @NonNull Runnable reconnectAction) {
        this.mRepeatingMainThreadTick = new RepeatingMainThreadTick(
            mainThreadHandler,
            () -> shouldSchedule(mRunning, mIntervalMinutes) ? intervalMillis(mIntervalMinutes) : 0L,
            reconnectAction,
            "SessionReconnectScheduler");
    }

    public void start(int intervalMinutes) {
        mRunning = true;
        mIntervalMinutes = intervalMinutes;
        mRepeatingMainThreadTick.start();
    }

    public void stop() {
        mRunning = false;
        mRepeatingMainThreadTick.stop();
    }

    boolean isScheduled() {
        return mRepeatingMainThreadTick.isScheduled();
    }

    static boolean shouldSchedule(boolean running, int intervalMinutes) {
        return running && intervalMinutes > 0;
    }

    static long intervalMillis(int intervalMinutes) {
        return (long) intervalMinutes * MILLISECONDS_PER_MINUTE;
    }
}
