package com.termux.app.settingslink;

public final class SettingsLinkUpdateGate {
    private SettingsLinkUpdateGate() {}

    public static SettingsLinkAction decide(Integer minVersionCode, int installedVersionCode) {
        return minVersionCode != null && minVersionCode > installedVersionCode
            ? SettingsLinkAction.START_APP_UPDATE : SettingsLinkAction.OPEN_TARGET;
    }
}
