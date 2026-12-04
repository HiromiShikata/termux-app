package com.termux.app.terminal;

import java.util.concurrent.atomic.AtomicInteger;

public final class AppForegroundState {
    private static final AtomicInteger STARTED_ACTIVITY_COUNT = new AtomicInteger();

    private AppForegroundState() {
    }

    public static void onActivityStarted() {
        STARTED_ACTIVITY_COUNT.incrementAndGet();
    }

    public static void onActivityStopped() {
        STARTED_ACTIVITY_COUNT.updateAndGet(count -> count > 0 ? count - 1 : 0);
    }

    public static boolean isInForeground() {
        return STARTED_ACTIVITY_COUNT.get() > 0;
    }

    public static void resetForTesting() {
        STARTED_ACTIVITY_COUNT.set(0);
    }
}
