package com.termux.app.browser;

import com.termux.app.settingslink.SettingsLinkParser;
import com.termux.app.settingslink.SettingsLinkRouter;

public final class BrowserSettingsLinkMessageHandler {
    private final SettingsLinkRouter router;

    public BrowserSettingsLinkMessageHandler(SettingsLinkRouter router) {
        this.router = router;
    }

    public void handle(String message) {
        if (SettingsLinkParser.isSettingsLinkUrl(message)) router.route(message);
    }
}
