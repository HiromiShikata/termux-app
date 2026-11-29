package com.termux.app.browser;

import com.termux.app.settingslink.SettingsLinkRouteResult;
import com.termux.app.settingslink.SettingsLinkRouter;

public final class BrowserSettingsLinkNavigation {
    private final SettingsLinkRouter router;
    private String rememberedConsumedUrl;

    public BrowserSettingsLinkNavigation(SettingsLinkRouter router) {
        this.router = router;
    }

    public boolean consumeOverrideUrlLoading(String url) {
        if (url == null) {
            rememberedConsumedUrl = null;
            return false;
        }
        SettingsLinkRouteResult result = router.route(url);
        if (result == SettingsLinkRouteResult.HANDLED) rememberedConsumedUrl = url;
        else rememberedConsumedUrl = null;
        return result == SettingsLinkRouteResult.HANDLED;
    }

    public BrowserVisitedHistoryDecision consumeVisitedHistoryUpdate(String url) {
        if (url != null && url.equals(rememberedConsumedUrl)) {
            rememberedConsumedUrl = null;
            return BrowserVisitedHistoryDecision.DUPLICATE_SETTINGS_LINK;
        }
        rememberedConsumedUrl = null;
        if (url == null) return BrowserVisitedHistoryDecision.NOT_SETTINGS_LINK;
        if (router.route(url) == SettingsLinkRouteResult.HANDLED) {
            rememberedConsumedUrl = url;
            return BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK;
        }
        return BrowserVisitedHistoryDecision.NOT_SETTINGS_LINK;
    }
}
