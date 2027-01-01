package com.termux.app.browser;

public final class OverlayRequestedHeight {
    private int rememberedHeightPx;

    public void remember(boolean layoutUnreliable, int heightPx) {
        if (!layoutUnreliable && heightPx > 0)
            rememberedHeightPx = heightPx;
    }

    public int resolve(boolean layoutUnreliable, int measuredHeightPx) {
        return layoutUnreliable && rememberedHeightPx > 0 ? rememberedHeightPx : measuredHeightPx;
    }
}
