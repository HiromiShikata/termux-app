package com.termux.app.browser;

public final class OverlaySessionBounds {
    private final int bottomOffsetPx;
    private final int heightPx;

    private OverlaySessionBounds(int bottomOffsetPx, int heightPx) {
        this.bottomOffsetPx = bottomOffsetPx;
        this.heightPx = heightPx;
    }

    public static OverlaySessionBounds of(int screenHeightPx, int imeHeightPx, int minimumHeightPx) {
        int halfScreenHeightPx = screenHeightPx / 2;
        int heightPx = imeHeightPx == 0
            ? halfScreenHeightPx
            : Math.min(halfScreenHeightPx,
                screenHeightPx - imeHeightPx - screenHeightPx / 4);
        return new OverlaySessionBounds(imeHeightPx, Math.max(minimumHeightPx, heightPx));
    }

    public int getBottomOffsetPx() {
        return bottomOffsetPx;
    }

    public int getHeightPx() {
        return heightPx;
    }
}
