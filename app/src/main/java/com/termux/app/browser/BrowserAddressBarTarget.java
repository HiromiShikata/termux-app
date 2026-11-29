package com.termux.app.browser;

import com.termux.app.settingslink.SettingsLinkEntryDecision;
import com.termux.app.settingslink.SettingsLinkEntryPoint;
import com.termux.app.settingslink.SettingsLinkEntryPolicy;

public final class BrowserAddressBarTarget {
    private final String url;
    private final boolean settingsLink;

    private BrowserAddressBarTarget(String url, boolean settingsLink) {
        this.url = url;
        this.settingsLink = settingsLink;
    }

    public static BrowserAddressBarTarget resolve(String input) {
        String url = BrowserUrlInput.normalize(input);
        boolean isSettingsLink = SettingsLinkEntryPolicy.decide(
            SettingsLinkEntryPoint.ADDRESS_BAR, url) == SettingsLinkEntryDecision.ROUTE_INSTEAD;
        return new BrowserAddressBarTarget(url, isSettingsLink);
    }

    public String getUrl() {
        return url;
    }

    public boolean isSettingsLink() {
        return settingsLink;
    }
}
