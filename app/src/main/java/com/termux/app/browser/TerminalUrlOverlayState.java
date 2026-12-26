package com.termux.app.browser;

public final class TerminalUrlOverlayState {
    private String pendingUrl;
    public TerminalUrlOverlayEffect onUrlTapped(String url, boolean canDrawOverlays) {
        if (canDrawOverlays) {
            pendingUrl = null;
            return TerminalUrlOverlayEffect.openCustomTab(url);
        }
        pendingUrl = url;
        return TerminalUrlOverlayEffect.requestOverlayPermission();
    }

    public TerminalUrlOverlayEffect onTabShown(boolean canDrawOverlays) {
        return canDrawOverlays ? TerminalUrlOverlayEffect.showOverlay()
            : TerminalUrlOverlayEffect.none();
    }

    public TerminalUrlOverlayEffect onTabHidden() {
        return TerminalUrlOverlayEffect.hideOverlay();
    }

    public TerminalUrlOverlayEffect onActivityResumed(boolean canDrawOverlays) {
        if (pendingUrl != null && canDrawOverlays) {
            String url = pendingUrl;
            pendingUrl = null;
            return TerminalUrlOverlayEffect.openCustomTab(url);
        }
        if (canDrawOverlays) return TerminalUrlOverlayEffect.hideOverlay();
        return TerminalUrlOverlayEffect.none();
    }
}
