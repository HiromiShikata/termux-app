package com.termux.app.settingslink;

public enum SettingsLinkTarget {
    SESSION_DEFINITION_CONFIG("session-definition-config"),
    SETTINGS("settings");

    private final String wireName;

    SettingsLinkTarget(String wireName) {
        this.wireName = wireName;
    }

    public String getWireName() {
        return wireName;
    }

    public static SettingsLinkTarget fromWireName(String wireName) {
        for (SettingsLinkTarget target : values()) {
            if (target.wireName.equals(wireName)) return target;
        }
        return null;
    }
}
