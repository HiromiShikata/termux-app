package com.termux.app.browser;

public final class TerminalUrlOverlayState {
    private String pendingUrl;
    private boolean tabOpen;

    public TerminalUrlOverlayEffect onUrlTapped(String url, boolean canDrawOverlays) {
        if (canDrawOverlays) {
            pendingUrl = null;
            tabOpen = true;
            return TerminalUrlOverlayEffect.openCustomTab(url);
        }
        pendingUrl = url;
        return TerminalUrlOverlayEffect.requestOverlayPermission();
    }

    public TerminalUrlOverlayEffect onTabShown(boolean canDrawOverlays) {
        tabOpen = true;
        return canDrawOverlays ? TerminalUrlOverlayEffect.showOverlay()
            : TerminalUrlOverlayEffect.none();
    }

    public TerminalUrlOverlayEffect onTabHidden() {
        tabOpen = false;
        return TerminalUrlOverlayEffect.hideOverlay();
    }

    public TerminalUrlOverlayEffect onActivityResumed(boolean canDrawOverlays) {
        return onActivityResumed(canDrawOverlays, false);
    }

    public TerminalUrlOverlayEffect onActivityResumed(boolean canDrawOverlays,
        boolean sharesScreenWithOtherWindows) {
        if (!canDrawOverlays) {
            pendingUrl = null;
            return TerminalUrlOverlayEffect.none();
        }
        if (pendingUrl != null) {
            String url = pendingUrl;
            pendingUrl = null;
            tabOpen = true;
            return TerminalUrlOverlayEffect.openCustomTab(url);
        }
        if (tabOpen && sharesScreenWithOtherWindows)
            return TerminalUrlOverlayEffect.none();
        tabOpen = false;
        return TerminalUrlOverlayEffect.hideOverlay();
    }
}
