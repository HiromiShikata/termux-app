package com.termux.app.browser;

import android.view.View;
import android.view.ViewGroup;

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

    public static int heightBelowBrowser(View root, View mainContainer, int dividerHeightPx,
                                         float browserRatio) {
        int mainContainerTopInRoot = 0;
        for (View view = mainContainer; view != null && view != root; view = (View) view.getParent()) {
            mainContainerTopInRoot += view.getTop();
        }
        int rootBottomMargin = root.getLayoutParams() instanceof ViewGroup.MarginLayoutParams
            ? ((ViewGroup.MarginLayoutParams) root.getLayoutParams()).bottomMargin : 0;
        return heightBelowBrowser(root.getHeight() + rootBottomMargin, root.getPaddingBottom(),
            mainContainerTopInRoot, mainContainer.getHeight() + rootBottomMargin, dividerHeightPx,
            browserRatio);
    }

    public static int heightBelowBrowser(int rootHeight, int rootPaddingBottom,
                                         int mainContainerTopInRoot, int mainContainerHeight,
                                         int dividerHeight, float browserRatio) {
        return rootHeight - rootPaddingBottom - mainContainerTopInRoot
            - Math.round((mainContainerHeight - dividerHeight) * browserRatio) - dividerHeight;
    }
}
