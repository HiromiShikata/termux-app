package com.termux.app.sessiondefinition;

import java.util.concurrent.atomic.AtomicBoolean;

public final class PendingSessionDefinitionReload {

    private static final AtomicBoolean PENDING = new AtomicBoolean();

    private PendingSessionDefinitionReload() {
    }

    public static void request() {
        PENDING.set(true);
    }

    public static boolean consume() {
        return PENDING.compareAndSet(true, false);
    }

    public static void runIfPending(Runnable load) {
        if (consume()) load.run();
    }
}
