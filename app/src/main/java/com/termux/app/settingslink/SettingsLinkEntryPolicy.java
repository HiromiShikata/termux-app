package com.termux.app.settingslink;

public final class SettingsLinkEntryPolicy {
    private SettingsLinkEntryPolicy() {}

    public static SettingsLinkEntryDecision decide(SettingsLinkEntryPoint point, String url) {
        if (!SettingsLinkParser.isSettingsLinkUrl(url == null ? null : url.trim())) {
            return SettingsLinkEntryDecision.ALLOW;
        }
        return point == SettingsLinkEntryPoint.RESTORE
            ? SettingsLinkEntryDecision.DROP_ON_RESTORE
            : SettingsLinkEntryDecision.ROUTE_INSTEAD;
    }
}
