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

    /**
     * Resume happens for reasons unrelated to the Custom Tab (for example a returning
     * permission screen). While the tab is still open the overlay must stay, so only a
     * resume with no open tab and no pending URL hides it.
     */
    public TerminalUrlOverlayEffect onActivityResumed(boolean canDrawOverlays) {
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
        if (tabOpen) return TerminalUrlOverlayEffect.none();
        return TerminalUrlOverlayEffect.hideOverlay();
    }
}
