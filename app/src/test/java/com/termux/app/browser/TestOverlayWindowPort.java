package com.termux.app.browser;

import android.view.View;
import android.view.WindowManager;

public class TestOverlayWindowPort implements OverlayWindowPort {
    View addedView;
    WindowManager.LayoutParams addedParams;
    View updatedView;
    WindowManager.LayoutParams updatedParams;
    View removedView;
    int addCount;
    int updateCount;
    int removeCount;

    @Override
    public void addOverlayView(View view, WindowManager.LayoutParams params) {
        addCount++;
        addedView = view;
        addedParams = params;
    }

    @Override
    public void updateOverlayView(View view, WindowManager.LayoutParams params) {
        updateCount++;
        updatedView = view;
        updatedParams = params;
    }

    @Override
    public void removeOverlayView(View view) {
        removeCount++;
        removedView = view;
    }
}
