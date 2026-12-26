package com.termux.app.browser;

import android.view.View;
import android.view.WindowManager;

public interface OverlayWindowPort {
    void addOverlayView(View view, WindowManager.LayoutParams params);

    void updateOverlayView(View view, WindowManager.LayoutParams params);

    void removeOverlayView(View view);
}
