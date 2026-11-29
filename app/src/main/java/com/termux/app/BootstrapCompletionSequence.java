package com.termux.app;

public final class BootstrapCompletionSequence {

    private BootstrapCompletionSequence() {
    }

    public static void run(Runnable createStartupSessions, Runnable eagerLoadAllSessions,
                           Runnable routePendingInboundBrowserUrl) {
        createStartupSessions.run();
        eagerLoadAllSessions.run();
        routePendingInboundBrowserUrl.run();
    }
}
