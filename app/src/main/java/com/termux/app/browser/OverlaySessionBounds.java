package com.termux.app.browser;

public final class OverlaySessionBounds {
    private final int bottomOffsetPx;
    private final int heightPx;

    private OverlaySessionBounds(int bottomOffsetPx, int heightPx) {
        this.bottomOffsetPx = bottomOffsetPx;
        this.heightPx = heightPx;
    }

    public static OverlaySessionBounds of(int screenHeightPx, int imeHeightPx, int minimumHeightPx,
                                          int requestedHeightPx) {
        int contentHeightPx = imeHeightPx == 0
            ? Math.min(requestedHeightPx, screenHeightPx)
            : Math.min(requestedHeightPx, screenHeightPx - imeHeightPx - screenHeightPx / 4);
        return new OverlaySessionBounds(imeHeightPx,
            Math.max(minimumHeightPx, contentHeightPx));
    }

    public int getBottomOffsetPx() { return bottomOffsetPx; }
    public int getHeightPx() { return heightPx; }

    public static int heightBelowBrowser(int rootHeight, int rootPaddingBottom,
                                         int mainContainerTopInRoot, int mainContainerHeight,
                                         int dividerHeight, float browserRatio) {
        return rootHeight - rootPaddingBottom - mainContainerTopInRoot
            - Math.round((mainContainerHeight - dividerHeight) * browserRatio) - dividerHeight;
    }
}
