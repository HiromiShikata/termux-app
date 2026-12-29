package com.termux.app.browser;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.LinearLayout;
import androidx.core.view.WindowInsetsCompat;

public final class TerminalSessionOverlay {
    private final Context context;
    private final OverlayWindowPort windowPort;
    private final int navigationBarHeightPx;
    private int screenHeightPx;
    private final int minimumHeightPx;
    private final LinearLayout overlayRoot;
    private final WindowManager.LayoutParams windowParams;
    private View contentRoot;
    private ViewGroup contentParent;
    private int contentIndex;
    private ViewGroup.LayoutParams contentLayoutParams;
    private int contentPaddingLeft, contentPaddingTop, contentPaddingRight, contentPaddingBottom;
    private View browserContentContainer, browserTerminalDivider, browserTabBar;
    private int browserContentVisibility, browserDividerVisibility, browserTabBarVisibility;
    private View terminalView, textInput;
    private ViewTreeObserver.OnWindowFocusChangeListener pendingSoftInputShowListener;
    private boolean showing, disposed;
    private int imeHeightPx;
    private int requestedHeightPx;

    public TerminalSessionOverlay(Context context, OverlayWindowPort windowPort,
                                  int screenHeightPx, int minimumHeightPx) {
        this.context = context;
        this.windowPort = windowPort;
        this.screenHeightPx = screenHeightPx;
        this.minimumHeightPx = minimumHeightPx;
        int navigationBarHeightResourceId = context.getResources().getIdentifier(
            "navigation_bar_height", "dimen", "android");
        navigationBarHeightPx = navigationBarHeightResourceId == 0
            ? 0 : context.getResources().getDimensionPixelSize(navigationBarHeightResourceId);
        overlayRoot = new LinearLayout(context) {
            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    if (contains(terminalView, event) || contains(textInput, event)) activateInput(contains(textInput, event));
                } else if (event.getActionMasked() == MotionEvent.ACTION_OUTSIDE) restoreNonFocusableWindow();
                return super.dispatchTouchEvent(event);
            }
        };
        overlayRoot.setOrientation(LinearLayout.VERTICAL);
        overlayRoot.setBackgroundColor(Color.BLACK);
        overlayRoot.setFocusableInTouchMode(true);
        overlayRoot.setOnApplyWindowInsetsListener((view, insets) -> {
            WindowInsetsCompat compat = WindowInsetsCompat.toWindowInsetsCompat(insets, view);
            onImeHeightChanged(compat.isVisible(WindowInsetsCompat.Type.ime())
                ? compat.getInsets(WindowInsetsCompat.Type.ime()).bottom : 0);
            return WindowInsetsCompat.CONSUMED.toWindowInsets();
        });
        windowParams = new WindowManager.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            1, Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
            baseWindowFlags() | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        windowParams.gravity = Gravity.BOTTOM;
        windowParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
    }

    public void show(View contentRoot, View browserContentContainer, View browserTerminalDivider,
                     View browserTabBar, View terminalView, View textInput, int requestedHeightPx) {
        if (disposed) return;
        if (showing) { hide(); return; }
        this.contentRoot = contentRoot;
        this.browserContentContainer = browserContentContainer;
        this.browserTerminalDivider = browserTerminalDivider;
        this.browserTabBar = browserTabBar;
        this.terminalView = terminalView;
        this.textInput = textInput;
        this.requestedHeightPx = requestedHeightPx;
        contentParent = requireParent(contentRoot);
        contentIndex = contentParent.indexOfChild(contentRoot);
        contentLayoutParams = contentRoot.getLayoutParams();
        contentPaddingLeft = contentRoot.getPaddingLeft(); contentPaddingTop = contentRoot.getPaddingTop();
        contentPaddingRight = contentRoot.getPaddingRight(); contentPaddingBottom = contentRoot.getPaddingBottom();
        browserContentVisibility = visibility(browserContentContainer);
        browserDividerVisibility = visibility(browserTerminalDivider);
        browserTabBarVisibility = visibility(browserTabBar);
        if (browserContentContainer != null) browserContentContainer.setVisibility(View.GONE);
        if (browserTerminalDivider != null) browserTerminalDivider.setVisibility(View.GONE);
        if (browserTabBar != null) browserTabBar.setVisibility(View.GONE);
        contentParent.removeView(contentRoot);
        overlayRoot.addView(contentRoot, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        contentRoot.setPadding(0, 0, 0, 0);
        imeHeightPx = 0;
        windowParams.flags = baseWindowFlags() | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        windowParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
        windowParams.height = OverlaySessionBounds.of(screenHeightPx, 0, minimumHeightPx, requestedHeightPx).getHeightPx();
        showing = true;
        windowPort.addOverlayView(overlayRoot, windowParams);
    }

    public <T extends View> T findViewById(int id) { return showing ? overlayRoot.findViewById(id) : null; }

    public void onImeHeightChanged(int imeHeightPx) {
        imeHeightPx = imeHeightPx <= navigationBarHeightPx ? 0 : imeHeightPx;
        boolean wasVisible = this.imeHeightPx > 0;
        this.imeHeightPx = imeHeightPx;
        if (!showing) return;
        OverlaySessionBounds bounds = OverlaySessionBounds.of(screenHeightPx, imeHeightPx, minimumHeightPx, requestedHeightPx);
        overlayRoot.setPadding(0, 0, 0, imeHeightPx);
        windowParams.height = imeHeightPx + bounds.getHeightPx();
        if (wasVisible && imeHeightPx == 0) restoreNonFocusableWindow();
        windowPort.updateOverlayView(overlayRoot, windowParams);
    }
    public void onScreenHeightChanged(int screenHeightPx) {
        this.screenHeightPx = screenHeightPx;
        if (!showing) return;
        OverlaySessionBounds b = OverlaySessionBounds.of(screenHeightPx, imeHeightPx, minimumHeightPx, requestedHeightPx);
        windowParams.height = imeHeightPx + b.getHeightPx();
        windowPort.updateOverlayView(overlayRoot, windowParams);
    }
    public void dispose() { if (!disposed) { hide(); disposed = true; } }
    public void hide() {
        if (!showing) return;
        overlayRoot.removeView(contentRoot);
        contentRoot.setPadding(contentPaddingLeft, contentPaddingTop, contentPaddingRight, contentPaddingBottom);
        contentParent.addView(contentRoot, contentIndex, contentLayoutParams);
        if (browserContentContainer != null) browserContentContainer.setVisibility(browserContentVisibility);
        if (browserTerminalDivider != null) browserTerminalDivider.setVisibility(browserDividerVisibility);
        if (browserTabBar != null) browserTabBar.setVisibility(browserTabBarVisibility);
        windowPort.removeOverlayView(overlayRoot);
        contentRoot = null; contentParent = null; showing = false;
    }
    public boolean isShowing() { return showing; }

    public void onToggleSoftKeyboardRequest() {
        if (!showing) return;
        if ((windowParams.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0) {
            activateInput(textInput != null && textInput.hasFocus());
            return;
        }
        InputMethodManager manager = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (manager != null) manager.toggleSoftInput(0, 0);
    }

    public void hideKeyboardAndRestoreNonFocusableWindow() {
        if (!showing) return;
        InputMethodManager manager = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (manager != null) manager.hideSoftInputFromWindow(overlayRoot.getWindowToken(), 0);
        if (pendingSoftInputShowListener != null) {
            overlayRoot.getViewTreeObserver().removeOnWindowFocusChangeListener(pendingSoftInputShowListener);
            pendingSoftInputShowListener = null;
        }
        restoreNonFocusableWindow();
    }

    public void keepBrowserHidden() {
        if (!showing) return;
        browserContentVisibility = visibility(browserContentContainer);
        browserDividerVisibility = visibility(browserTerminalDivider);
        if (browserContentContainer != null) browserContentContainer.setVisibility(View.GONE);
        if (browserTerminalDivider != null) browserTerminalDivider.setVisibility(View.GONE);
    }
    public void setBackgroundColor(int color) { overlayRoot.setBackgroundColor(Color.rgb(Color.red(color), Color.green(color), Color.blue(color))); }

    private void activateInput(boolean input) {
        if ((windowParams.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0) {
            windowParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                windowParams.flags &= ~WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
                windowParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
            }
            windowPort.updateOverlayView(overlayRoot, windowParams);
        }
        View focusView = input ? textInput : terminalView;
        if (focusView != null) {
            focusView.requestFocus();
            InputMethodManager manager = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (manager != null) {
                if (overlayRoot.hasWindowFocus()) {
                    manager.showSoftInput(focusView, InputMethodManager.SHOW_IMPLICIT);
                } else {
                    pendingSoftInputShowListener = new ViewTreeObserver.OnWindowFocusChangeListener() {
                        @Override public void onWindowFocusChanged(boolean hasFocus) {
                            if (!hasFocus) return;
                            overlayRoot.getViewTreeObserver().removeOnWindowFocusChangeListener(pendingSoftInputShowListener);
                            pendingSoftInputShowListener = null;
                            manager.showSoftInput(focusView, InputMethodManager.SHOW_IMPLICIT);
                        }
                    };
                    overlayRoot.getViewTreeObserver().addOnWindowFocusChangeListener(pendingSoftInputShowListener);
                }
            }
        }
    }
    private void restoreNonFocusableWindow() {
        boolean changed = false;
        if ((windowParams.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) == 0) {
            windowParams.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            changed = true;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            if ((windowParams.flags & WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN) == 0) {
                windowParams.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
                changed = true;
            }
            if (windowParams.softInputMode != WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING) {
                windowParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
                changed = true;
            }
        }
        if (changed) windowPort.updateOverlayView(overlayRoot, windowParams);
    }
    private static int baseWindowFlags() { return WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH; }
    private static int visibility(View view) { return view == null ? View.GONE : view.getVisibility(); }
    private static boolean contains(View view, MotionEvent event) { if (view == null || !view.isShown()) return false; int[] p = new int[2]; view.getLocationOnScreen(p); float x = event.getRawX(), y = event.getRawY(); return x >= p[0] && x < p[0] + view.getWidth() && y >= p[1] && y < p[1] + view.getHeight(); }
    private static ViewGroup requireParent(View view) { if (!(view.getParent() instanceof ViewGroup)) throw new IllegalArgumentException("Overlay views must have a ViewGroup parent"); return (ViewGroup) view.getParent(); }
}
