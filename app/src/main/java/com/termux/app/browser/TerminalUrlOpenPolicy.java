package com.termux.app.browser;

public final class TerminalUrlOpenPolicy {
    public enum TerminalUrlOpenAction {
        OPEN_CUSTOM_TAB_WITH_SESSION_OVERLAY,
        REQUEST_OVERLAY_PERMISSION_THEN_OPEN_CUSTOM_TAB
    }

    private TerminalUrlOpenPolicy() {
    }

    public static TerminalUrlOpenAction actionFor(boolean canDrawOverlays) {
        return canDrawOverlays
            ? TerminalUrlOpenAction.OPEN_CUSTOM_TAB_WITH_SESSION_OVERLAY
            : TerminalUrlOpenAction.REQUEST_OVERLAY_PERMISSION_THEN_OPEN_CUSTOM_TAB;
    }
}
