package com.termux.app.settingslink;

public final class SettingsLinkEntryPolicy {
    private SettingsLinkEntryPolicy() {}

    public static SettingsLinkEntryDecision decide(SettingsLinkEntryPoint point, String url) {
        String trimmedUrl = url == null ? null : url.trim();
        if (!SettingsLinkParser.isSettingsLinkUrl(trimmedUrl)
            && !SettingsLinkParser.uminoseisakuSettingsLinkPathMatches(trimmedUrl)) {
            return SettingsLinkEntryDecision.ALLOW;
        }
        return point == SettingsLinkEntryPoint.RESTORE
            ? SettingsLinkEntryDecision.DROP_ON_RESTORE
            : SettingsLinkEntryDecision.ROUTE_INSTEAD;
    }
}
