package com.termux.app.browser;

import com.termux.app.settingslink.SettingsLinkRouteResult;
import com.termux.app.settingslink.SettingsLinkParser;
import com.termux.app.settingslink.SettingsLinkRouter;

public final class BrowserSettingsLinkNavigation {
    private final SettingsLinkRouter router;
    private String pendingUrl;

    public BrowserSettingsLinkNavigation(SettingsLinkRouter router) {
        this.router = router;
    }

    public boolean consumeOverrideUrlLoading(String url) {
        String trimmedUrl = url == null ? null : url.trim();
        if (!SettingsLinkParser.isSettingsLinkUrl(trimmedUrl)) {
            pendingUrl = null;
            return false;
        }
        SettingsLinkRouteResult result = router.route(trimmedUrl);
        if (result == SettingsLinkRouteResult.HANDLED) {
            pendingUrl = trimmedUrl;
            return true;
        }
        pendingUrl = null;
        return false;
    }

    public BrowserVisitedHistoryDecision consumeVisitedHistoryUpdate(String url) {
        String trimmedUrl = url == null ? null : url.trim();
        if (trimmedUrl == null) {
            pendingUrl = null;
            return BrowserVisitedHistoryDecision.NOT_SETTINGS_LINK;
        }
        if (trimmedUrl.equals(pendingUrl) && SettingsLinkParser.isSettingsLinkUrl(trimmedUrl)) {
            pendingUrl = null;
            return BrowserVisitedHistoryDecision.DUPLICATE_SETTINGS_LINK;
        }
        pendingUrl = null;
        if (router.route(trimmedUrl) == SettingsLinkRouteResult.HANDLED) {
            pendingUrl = trimmedUrl;
            return BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK;
        }
        return BrowserVisitedHistoryDecision.NOT_SETTINGS_LINK;
    }

    public void onNavigationStarted() {
        pendingUrl = null;
    }
}
