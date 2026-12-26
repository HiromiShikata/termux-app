package com.termux.app.browser;

public final class TerminalUrlOverlayDispatch {
    public interface Actions {
        void openCustomTab(String url);
        void showOverlay();
        void requestOverlayPermission();
        void hideOverlay();
    }

    private final Actions actions;

    public TerminalUrlOverlayDispatch(Actions actions) {
        this.actions = actions;
    }

    public void apply(TerminalUrlOverlayEffect effect) {
        if (effect == null) return;
        switch (effect.getKind()) {
            case OPEN_CUSTOM_TAB:
                actions.openCustomTab(effect.getUrl());
                break;
            case SHOW_OVERLAY:
                actions.showOverlay();
                break;
            case REQUEST_OVERLAY_PERMISSION:
                actions.requestOverlayPermission();
                break;
            case HIDE_OVERLAY:
                actions.hideOverlay();
                break;
            case NONE:
                break;
        }
    }
}
