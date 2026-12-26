package com.termux.app.browser;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.inputmethod.InputMethodManager;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;

import androidx.core.view.WindowInsetsCompat;

public final class TerminalSessionOverlay {
    private final Context context;
    private final OverlayWindowPort windowPort;
    private int screenHeightPx;
    private final int minimumHeightPx;
    private final LinearLayout overlayRoot;
    private final WindowManager.LayoutParams windowParams;
    private View sessionView;
    private View extraKeysView;
    private ViewGroup sessionParent;
    private ViewGroup extraKeysParent;
    private int sessionIndex;
    private int extraKeysIndex;
    private ViewGroup.LayoutParams sessionLayoutParams;
    private ViewGroup.LayoutParams extraKeysLayoutParams;
    private boolean showing;
    private boolean disposed;
    private int imeHeightPx;

    public TerminalSessionOverlay(Context context, OverlayWindowPort windowPort,
                                  int screenHeightPx, int minimumHeightPx) {
        this.context = context;
        this.windowPort = windowPort;
        this.screenHeightPx = screenHeightPx;
        this.minimumHeightPx = minimumHeightPx;
        overlayRoot = new LinearLayout(context) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) activateInput();
                else if (event.getActionMasked() == MotionEvent.ACTION_OUTSIDE)
                    restoreNonFocusableWindow();
                return super.dispatchTouchEvent(event);
            }
        };
        overlayRoot.setOrientation(LinearLayout.VERTICAL);
        overlayRoot.setBackgroundColor(Color.BLACK);
        overlayRoot.setFocusableInTouchMode(true);
        overlayRoot.setOnApplyWindowInsetsListener((view, windowInsets) -> {
            WindowInsetsCompat compatInsets = WindowInsetsCompat.toWindowInsetsCompat(windowInsets, view);
            int imeHeightPx = compatInsets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            onImeHeightChanged(compatInsets.isVisible(WindowInsetsCompat.Type.ime()) ? imeHeightPx : 0);
            return windowInsets;
        });
        windowParams = new WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            OverlaySessionBounds.of(screenHeightPx, 0, minimumHeightPx).getHeightPx(),
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE,
            baseWindowFlags() | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT);
        windowParams.gravity = Gravity.BOTTOM;
        windowParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
    }

    public void show(View sessionView, View extraKeysView) {
        if (disposed || showing) return;
        this.sessionView = sessionView;
        this.extraKeysView = extraKeysView;
        sessionParent = requireParent(sessionView);
        extraKeysParent = extraKeysView == null ? null : requireParent(extraKeysView);
        sessionIndex = sessionParent.indexOfChild(sessionView);
        sessionLayoutParams = sessionView.getLayoutParams();
        if (extraKeysView != null) {
            extraKeysIndex = extraKeysParent.indexOfChild(extraKeysView);
            extraKeysLayoutParams = extraKeysView.getLayoutParams();
        }
        sessionParent.removeView(sessionView);
        overlayRoot.addView(sessionView,
            new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        if (extraKeysView != null) {
            extraKeysParent.removeView(extraKeysView);
            int extraKeysHeight = extraKeysView.getHeight();
            if (extraKeysHeight <= 0 && extraKeysLayoutParams.height > 0)
                extraKeysHeight = extraKeysLayoutParams.height;
            if (extraKeysHeight <= 0)
                extraKeysHeight = 1;
            overlayRoot.addView(extraKeysView,
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    extraKeysHeight));
        }
        imeHeightPx = 0;
        overlayRoot.setPadding(0, 0, 0, 0);
        windowParams.flags = baseWindowFlags() | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        windowParams.y = 0;
        windowParams.height = OverlaySessionBounds.of(screenHeightPx, 0, minimumHeightPx).getHeightPx();
        showing = true;
        windowPort.addOverlayView(overlayRoot, windowParams);
    }

    public void onImeHeightChanged(int imeHeightPx) {
        boolean wasImeVisible = this.imeHeightPx > 0;
        this.imeHeightPx = imeHeightPx;
        if (!showing) return;
        OverlaySessionBounds bounds = OverlaySessionBounds.of(screenHeightPx, imeHeightPx, minimumHeightPx);
        overlayRoot.setPadding(0, 0, 0, imeHeightPx);
        windowParams.y = 0;
        windowParams.height = imeHeightPx + bounds.getHeightPx();
        if (wasImeVisible && imeHeightPx == 0) restoreNonFocusableWindow();
        windowPort.updateOverlayView(overlayRoot, windowParams);
    }

    public void onScreenHeightChanged(int screenHeightPx) {
        this.screenHeightPx = screenHeightPx;
        if (!showing) return;
        OverlaySessionBounds bounds = OverlaySessionBounds.of(screenHeightPx, imeHeightPx, minimumHeightPx);
        windowParams.y = 0;
        windowParams.height = imeHeightPx + bounds.getHeightPx();
        windowPort.updateOverlayView(overlayRoot, windowParams);
    }

    public void dispose() {
        if (disposed) return;
        hide();
        disposed = true;
    }

    public void hide() {
        if (!showing) return;
        overlayRoot.removeView(sessionView);
        sessionParent.addView(sessionView, sessionIndex, sessionLayoutParams);
        if (extraKeysView != null) {
            overlayRoot.removeView(extraKeysView);
            extraKeysParent.addView(extraKeysView, extraKeysIndex, extraKeysLayoutParams);
        }
        windowPort.removeOverlayView(overlayRoot);
        sessionView = null;
        extraKeysView = null;
        sessionParent = null;
        extraKeysParent = null;
        showing = false;
    }

    public boolean isShowing() {
        return showing;
    }

    public void setBackgroundColor(int color) {
        overlayRoot.setBackgroundColor(Color.rgb(Color.red(color), Color.green(color), Color.blue(color)));
    }

    private void activateInput() {
        if ((windowParams.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0) {
            windowParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            windowPort.updateOverlayView(overlayRoot, windowParams);
        }
        if (sessionView != null) {
            sessionView.requestFocus();
            InputMethodManager inputMethodManager =
                (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (inputMethodManager != null)
                inputMethodManager.showSoftInput(sessionView, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void restoreNonFocusableWindow() {
        if ((windowParams.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) == 0) {
            windowParams.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            windowPort.updateOverlayView(overlayRoot, windowParams);
        }
    }

    private static int baseWindowFlags() {
        return WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
    }

    private static ViewGroup requireParent(View view) {
        if (!(view.getParent() instanceof ViewGroup)) {
            throw new IllegalArgumentException("Overlay views must have a ViewGroup parent");
        }
        return (ViewGroup) view.getParent();
    }
}
