package com.termux.app.browser;

public final class TerminalUrlOverlayEffect {
    public enum Kind {
        NONE,
        OPEN_CUSTOM_TAB,
        SHOW_OVERLAY,
        REQUEST_OVERLAY_PERMISSION,
        HIDE_OVERLAY
    }

    private final Kind kind;
    private final String url;

    private TerminalUrlOverlayEffect(Kind kind, String url) {
        this.kind = kind;
        this.url = url;
    }

    public static TerminalUrlOverlayEffect none() {
        return new TerminalUrlOverlayEffect(Kind.NONE, null);
    }

    public static TerminalUrlOverlayEffect openCustomTab(String url) {
        return new TerminalUrlOverlayEffect(Kind.OPEN_CUSTOM_TAB, url);
    }

    public static TerminalUrlOverlayEffect showOverlay() {
        return new TerminalUrlOverlayEffect(Kind.SHOW_OVERLAY, null);
    }

    public static TerminalUrlOverlayEffect requestOverlayPermission() {
        return new TerminalUrlOverlayEffect(Kind.REQUEST_OVERLAY_PERMISSION, null);
    }

    public static TerminalUrlOverlayEffect hideOverlay() {
        return new TerminalUrlOverlayEffect(Kind.HIDE_OVERLAY, null);
    }

    public Kind getKind() {
        return kind;
    }

    public String getUrl() {
        return url;
    }
}
