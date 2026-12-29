package com.termux.app.browser;

public final class OverlayRequestedHeight {
    private int rememberedHeightPx;

    public void remember(boolean keyboardOpen, int heightPx) {
        if (!keyboardOpen && heightPx > 0)
            rememberedHeightPx = heightPx;
    }

    public int resolve(boolean keyboardOpen, int measuredHeightPx) {
        return keyboardOpen && rememberedHeightPx > 0 ? rememberedHeightPx : measuredHeightPx;
    }
}
