package com.termux.app.browser;

import android.graphics.Color;
import android.inputmethodservice.InputMethodService;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

public final class FloatingTestInputMethod extends InputMethodService {

    private View floatingView;

    @Override
    public View onCreateInputView() {
        FrameLayout container = new FrameLayout(this);
        container.setBackgroundColor(Color.TRANSPARENT);
        floatingView = new View(this);
        floatingView.setBackgroundColor(Color.rgb(64, 128, 192));
        int size = Math.round(160 * getResources().getDisplayMetrics().density);
        FrameLayout.LayoutParams layout = new FrameLayout.LayoutParams(
            Math.round(240 * getResources().getDisplayMetrics().density), size, Gravity.CENTER);
        container.addView(floatingView, layout);
        return container;
    }

    @Override
    public void onComputeInsets(Insets outInsets) {
        super.onComputeInsets(outInsets);
        int height = getWindow().getWindow().getDecorView().getHeight();
        outInsets.contentTopInsets = height;
        outInsets.visibleTopInsets = height;
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION;
        outInsets.touchableRegion.setEmpty();
        if (floatingView != null) {
            int[] location = new int[2];
            floatingView.getLocationInWindow(location);
            outInsets.touchableRegion.set(location[0], location[1],
                location[0] + floatingView.getWidth(), location[1] + floatingView.getHeight());
        }
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        return false;
    }
}
