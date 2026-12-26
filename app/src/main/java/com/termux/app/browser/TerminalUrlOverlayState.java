package com.termux.app.browser;

public final class TerminalUrlOverlayState {
    private String pendingUrl;
    private boolean tabAwaited;
    private boolean activityPausedForTab;

    public TerminalUrlOverlayEffect onUrlTapped(String url, boolean canDrawOverlays) {
        if (canDrawOverlays) {
            pendingUrl = null;
            tabAwaited = true;
            activityPausedForTab = false;
            return TerminalUrlOverlayEffect.showOverlayAndOpenCustomTab(url);
        }
        pendingUrl = url;
        return TerminalUrlOverlayEffect.requestOverlayPermission();
    }

    public TerminalUrlOverlayEffect onActivityPaused() {
        if (tabAwaited) activityPausedForTab = true;
        return TerminalUrlOverlayEffect.none();
    }

    public TerminalUrlOverlayEffect onActivityResumed(boolean canDrawOverlays) {
        if (pendingUrl != null && canDrawOverlays) {
            String url = pendingUrl;
            pendingUrl = null;
            tabAwaited = true;
            activityPausedForTab = false;
            return TerminalUrlOverlayEffect.showOverlayAndOpenCustomTab(url);
        }
        if (tabAwaited && activityPausedForTab) {
            tabAwaited = false;
            activityPausedForTab = false;
            return TerminalUrlOverlayEffect.hideOverlay();
        }
        return TerminalUrlOverlayEffect.none();
    }
}
