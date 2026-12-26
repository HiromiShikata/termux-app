package com.termux.app.browser;

public final class TerminalUrlOverlayDispatch {
    public interface Actions {
        void showOverlayAndOpenCustomTab(String url);
        void requestOverlayPermission();
        void hideOverlay();
        void cancelPendingOverlayShow();
    }

    private final Actions actions;

    public TerminalUrlOverlayDispatch(Actions actions) {
        this.actions = actions;
    }

    public void apply(TerminalUrlOverlayEffect effect) {
        if (effect == null) return;
        switch (effect.getKind()) {
            case SHOW_OVERLAY_AND_OPEN_CUSTOM_TAB:
                actions.showOverlayAndOpenCustomTab(effect.getUrl());
                break;
            case REQUEST_OVERLAY_PERMISSION:
                actions.requestOverlayPermission();
                break;
            case HIDE_OVERLAY:
                actions.cancelPendingOverlayShow();
                actions.hideOverlay();
                break;
            case NONE:
                break;
        }
    }
}
