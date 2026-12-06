package com.termux.app;

public final class BootstrapCompletionSequence {

    private BootstrapCompletionSequence() {
    }

    public static void run(Runnable createStartupSessions, Runnable eagerLoadAllSessions,
                           Runnable routePendingInboundSettingsLinkUrl) {
        createStartupSessions.run();
        eagerLoadAllSessions.run();
        routePendingInboundSettingsLinkUrl.run();
    }
}
