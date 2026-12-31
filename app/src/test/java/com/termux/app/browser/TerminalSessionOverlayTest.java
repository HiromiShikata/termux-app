package com.termux.app.browser;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
public class TerminalSessionOverlayTest {

    @Test
    public void movesViewsIntoBottomOverlayAndRestoresOriginalPlacement() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout host = new FrameLayout(activity);
        View precedingView = new View(activity);
        FrameLayout contentRoot = new FrameLayout(activity);
        FrameLayout.LayoutParams contentParams = new FrameLayout.LayoutParams(120, 500);
        host.addView(precedingView, new FrameLayout.LayoutParams(120, 20));
        host.addView(contentRoot, contentParams);
        contentRoot.setPadding(1, 2, 3, 4);
        View sessionView = new View(activity);
        contentRoot.addView(sessionView, new FrameLayout.LayoutParams(120, 80));
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);

        overlay.show(contentRoot, null, null, null, sessionView, null, 500);
        Assert.assertTrue(overlay.isShowing());
        Assert.assertSame(windowPort.addedView, contentRoot.getParent());
        Assert.assertSame(contentRoot, sessionView.getParent());
        Assert.assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, windowPort.addedParams.type);
        Assert.assertEquals(Gravity.BOTTOM, windowPort.addedParams.gravity);
        Assert.assertEquals(1000 / 2, windowPort.addedParams.height);

        overlay.hide();
        Assert.assertFalse(overlay.isShowing());
        Assert.assertSame(host, contentRoot.getParent());
        Assert.assertEquals(1, host.indexOfChild(contentRoot));
        Assert.assertSame(contentParams, contentRoot.getLayoutParams());
        Assert.assertEquals(2, contentRoot.getPaddingTop());
        Assert.assertEquals(4, contentRoot.getPaddingBottom());
        Assert.assertSame(windowPort.addedView, windowPort.removedView);
        Assert.assertEquals(1, windowPort.removeCount);
    }

    @Test
    public void hidesBrowserContentDividerAndTabBarUntilOverlayIsHidden() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout contentRoot = new FrameLayout(activity);
        View browserContent = new View(activity);
        View browserDivider = new View(activity);
        View browserTabBar = new View(activity);
        View sessionView = new View(activity);
        host.addView(contentRoot, new FrameLayout.LayoutParams(120, 500));
        contentRoot.addView(browserContent, new FrameLayout.LayoutParams(120, 40));
        contentRoot.addView(browserDivider, new FrameLayout.LayoutParams(120, 8));
        contentRoot.addView(browserTabBar, new FrameLayout.LayoutParams(120, 32));
        contentRoot.addView(sessionView, new FrameLayout.LayoutParams(120, 80));

        overlay.show(contentRoot, browserContent, browserDivider, browserTabBar, sessionView, null, 500);

        Assert.assertEquals(View.GONE, browserContent.getVisibility());
        Assert.assertEquals(View.GONE, browserDivider.getVisibility());
        Assert.assertEquals(View.GONE, browserTabBar.getVisibility());

        overlay.hide();

        Assert.assertEquals(View.VISIBLE, browserContent.getVisibility());
        Assert.assertEquals(View.VISIBLE, browserDivider.getVisibility());
        Assert.assertEquals(View.VISIBLE, browserTabBar.getVisibility());
    }

    @Test
    @Config(sdk = 25)
    public void usesPhoneWindowTypeBelowApplicationOverlayApiLevel() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        View sessionView = new View(activity);
        View extraKeysView = new View(activity);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        originalParent.addView(sessionView, new FrameLayout.LayoutParams(100, 100));
        originalParent.addView(extraKeysView, new FrameLayout.LayoutParams(100, 40));

        overlay.show(originalParent, null, null, null, sessionView, null, 500);

        Assert.assertEquals(WindowManager.LayoutParams.TYPE_PHONE, windowPort.addedParams.type);
    }

    @Test
    public void keepsWindowAnchoredAndAddsKeyboardInsetBelowTheSession() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        View sessionView = new View(activity);
        View extraKeysView = new View(activity);

        overlay.onImeHeightChanged(300);
        Assert.assertNull(windowPort.updatedView);

        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        originalParent.addView(sessionView, new FrameLayout.LayoutParams(100, 100));
        originalParent.addView(extraKeysView, new FrameLayout.LayoutParams(100, 40));
        overlay.show(originalParent, null, null, null, sessionView, null, 500);
        overlay.onImeHeightChanged(300);

        Assert.assertSame(windowPort.addedView, windowPort.updatedView);
        Assert.assertEquals(1, windowPort.updateCount);
        Assert.assertEquals(0, windowPort.updatedParams.y);
        Assert.assertEquals(750, windowPort.updatedParams.height);
        Assert.assertEquals(300, windowPort.updatedView.getPaddingBottom());
    }

    @Test
    public void ignoresImeHeightEqualToNavigationBarHeight() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        View sessionView = new View(activity);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        originalParent.addView(sessionView, new FrameLayout.LayoutParams(100, 100));

        overlay.show(originalParent, null, null, null, sessionView, null, 500);
        int initialHeight = windowPort.addedParams.height;
        int initialPaddingBottom = windowPort.addedView.getPaddingBottom();
        int navigationBarHeightResourceId = activity.getResources().getIdentifier(
            "navigation_bar_height", "dimen", "android");
        int navigationBarHeight = navigationBarHeightResourceId == 0 ? 0
            : activity.getResources().getDimensionPixelSize(navigationBarHeightResourceId);

        overlay.onImeHeightChanged(navigationBarHeight);

        Assert.assertEquals(initialHeight, windowPort.updatedParams.height);
        Assert.assertEquals(initialPaddingBottom, windowPort.updatedView.getPaddingBottom());
    }

    @Test
    public void hidingWhenNotShownDoesNothing() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);

        overlay.hide();

        Assert.assertFalse(overlay.isShowing());
        Assert.assertNull(windowPort.removedView);
        Assert.assertEquals(0, windowPort.removeCount);
    }

    @Test
    public void togglingShownNonFocusableOverlayMakesItsWindowFocusable() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        originalParent.addView(new View(activity), new FrameLayout.LayoutParams(100, 100));

        overlay.show(originalParent, null, null, null, originalParent.getChildAt(0), null, 500);
        overlay.onToggleSoftKeyboardRequest();

        Assert.assertEquals(0, windowPort.updatedParams.flags
            & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
    }

    @Test
    public void hidingKeyboardRestoresNonFocusableWindowAfterInputActivation() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        View sessionView = new View(activity);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        originalParent.addView(sessionView, new FrameLayout.LayoutParams(100, 100));

        overlay.show(originalParent, null, null, null, sessionView, null, 500);
        overlay.onToggleSoftKeyboardRequest();
        overlay.hideKeyboardAndRestoreNonFocusableWindow();

        Assert.assertTrue((windowPort.updatedParams.flags
            & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0);
    }

    @Test
    public void togglingHiddenOverlayDoesNothing() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);

        overlay.onToggleSoftKeyboardRequest();

        Assert.assertNull(windowPort.updatedParams);
        Assert.assertEquals(0, windowPort.updateCount);
    }

    @Test
    public void disposesShownOverlayAndMakesLaterShowsNoOps() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        View precedingView = new View(activity);
        View sessionView = new View(activity);
        View extraKeysView = new View(activity);
        FrameLayout.LayoutParams sessionParams = new FrameLayout.LayoutParams(120, 80);
        FrameLayout.LayoutParams extraKeysParams = new FrameLayout.LayoutParams(120, 40);
        originalParent.addView(precedingView, new FrameLayout.LayoutParams(120, 20));
        originalParent.addView(sessionView, 1, sessionParams);
        originalParent.addView(extraKeysView, 2, extraKeysParams);
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);

        overlay.show(originalParent, null, null, null, sessionView, null, 500);
        overlay.dispose();

        Assert.assertFalse(overlay.isShowing());
        Assert.assertSame(originalParent, sessionView.getParent());
        Assert.assertSame(originalParent, extraKeysView.getParent());
        Assert.assertEquals(1, originalParent.indexOfChild(sessionView));
        Assert.assertEquals(2, originalParent.indexOfChild(extraKeysView));
        Assert.assertSame(sessionParams, sessionView.getLayoutParams());
        Assert.assertSame(extraKeysParams, extraKeysView.getLayoutParams());
        Assert.assertSame(windowPort.addedView, windowPort.removedView);
        Assert.assertEquals(1, windowPort.removeCount);

        overlay.show(originalParent, null, null, null, sessionView, null, 500);

        Assert.assertFalse(overlay.isShowing());
        Assert.assertEquals(1, windowPort.addCount);
        Assert.assertEquals(1, windowPort.removeCount);
    }

    @Test
    public void updatesBoundsForNewScreenHeightWhileShownAndStoresItWhileHidden() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        View sessionView = new View(activity);
        View extraKeysView = new View(activity);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        originalParent.addView(sessionView, new FrameLayout.LayoutParams(100, 100));
        originalParent.addView(extraKeysView, new FrameLayout.LayoutParams(100, 40));

        overlay.onScreenHeightChanged(400);
        overlay.show(originalParent, null, null, null, sessionView, null, 500);
        Assert.assertEquals(400, windowPort.addedParams.height);

        overlay.onImeHeightChanged(300);
        overlay.onScreenHeightChanged(1600);

        OverlaySessionBounds expected = OverlaySessionBounds.of(1600, 300, 100, 500);
        Assert.assertSame(windowPort.addedView, windowPort.updatedView);
        Assert.assertEquals(2, windowPort.updateCount);
        Assert.assertEquals(0, windowPort.updatedParams.y);
        Assert.assertEquals(300 + expected.getHeightPx(), windowPort.updatedParams.height);
        Assert.assertEquals(300, windowPort.updatedView.getPaddingBottom());

        overlay.hide();
        overlay.onScreenHeightChanged(450);
        overlay.show(originalParent, null, null, null, sessionView, null, 500);

        Assert.assertEquals(450, windowPort.addedParams.height);
    }

    @Test
    public void addsAnOpaqueBlackBackgroundToTheOverlayRoot() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        View sessionView = new View(activity);
        View extraKeysView = new View(activity);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        originalParent.addView(sessionView, new FrameLayout.LayoutParams(100, 100));
        originalParent.addView(extraKeysView, new FrameLayout.LayoutParams(100, 40));

        overlay.show(originalParent, null, null, null, sessionView, null, 500);

        Assert.assertTrue(windowPort.addedView.getBackground() instanceof ColorDrawable);
        ColorDrawable background = (ColorDrawable) windowPort.addedView.getBackground();
        Assert.assertEquals(Color.BLACK, background.getColor());
        Assert.assertEquals(255, background.getAlpha());
    }

    @Test
    public void appliesTheRequestedOverlayBackgroundColorAsOpaque() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        View sessionView = new View(activity);
        View extraKeysView = new View(activity);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        originalParent.addView(sessionView, new FrameLayout.LayoutParams(100, 100));
        originalParent.addView(extraKeysView, new FrameLayout.LayoutParams(100, 40));

        overlay.setBackgroundColor(0x12345678);
        overlay.show(originalParent, null, null, null, sessionView, null, 500);

        ColorDrawable background = (ColorDrawable) windowPort.addedView.getBackground();
        Assert.assertEquals(0xFF345678, background.getColor());
        Assert.assertEquals(255, background.getAlpha());
    }

    @Test
    public void keepsOverlayWindowAtScreenBottomWhenKeyboardIsHidden() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        View sessionView = new View(activity);
        View extraKeysView = new View(activity);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        originalParent.addView(sessionView, new FrameLayout.LayoutParams(100, 100));
        originalParent.addView(extraKeysView, new FrameLayout.LayoutParams(100, 40));

        overlay.show(originalParent, null, null, null, sessionView, null, 500);

        Assert.assertEquals(0, windowPort.addedParams.y);
        Assert.assertEquals(500, windowPort.addedParams.height);
        Assert.assertEquals(0, windowPort.addedView.getPaddingBottom());
    }

    @Test
    public void overlayWindowAllowsTouchesOutsideAndWatchesOutsideTouch() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        View sessionView = new View(activity);
        View extraKeysView = new View(activity);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        originalParent.addView(sessionView, new FrameLayout.LayoutParams(100, 100));
        originalParent.addView(extraKeysView, new FrameLayout.LayoutParams(100, 40));

        overlay.show(originalParent, null, null, null, sessionView, null, 500);

        int requiredFlags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        Assert.assertEquals(requiredFlags,
            windowPort.addedParams.flags & requiredFlags);
    }

    @Test
    public void outsideTouchRestoresNonFocusableWindowWithoutActivatingInput() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        View sessionView = new View(activity);
        View extraKeysView = new View(activity);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        originalParent.addView(sessionView, new FrameLayout.LayoutParams(100, 100));
        originalParent.addView(extraKeysView, new FrameLayout.LayoutParams(100, 40));

        overlay.show(originalParent, null, null, null, sessionView, null, 500);
        activity.setContentView(windowPort.addedView);
        windowPort.addedView.measure(
            View.MeasureSpec.makeMeasureSpec(120, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY));
        windowPort.addedView.layout(0, 0, 120, 500);
        windowPort.addedView.dispatchTouchEvent(MotionEvent.obtain(0, 0,
            MotionEvent.ACTION_DOWN, 10, 10, 0));
        int updatesBeforeOutsideTouch = windowPort.updateCount;
        windowPort.addedView.dispatchTouchEvent(MotionEvent.obtain(0, 10,
            MotionEvent.ACTION_OUTSIDE, -1, -1, 0));

        Assert.assertTrue((windowPort.updatedParams.flags
            & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0);
        Assert.assertTrue(windowPort.updateCount > updatesBeforeOutsideTouch);
    }

    @Test
    public void keyboardHiddenAfterShownRestoresNonFocusableWindow() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        View sessionView = new View(activity);
        View extraKeysView = new View(activity);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        originalParent.addView(sessionView, new FrameLayout.LayoutParams(100, 100));
        originalParent.addView(extraKeysView, new FrameLayout.LayoutParams(100, 40));

        overlay.show(originalParent, null, null, null, sessionView, null, 500);
        windowPort.addedView.dispatchTouchEvent(MotionEvent.obtain(0, 0,
            MotionEvent.ACTION_DOWN, 10, 10, 0));
        overlay.onImeHeightChanged(300);
        overlay.onImeHeightChanged(0);

        Assert.assertTrue((windowPort.updatedParams.flags
            & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0);
    }

    @Test
    @Config(sdk = 29)
    public void activeInputIsLaidOutAboveTheKeyboardWhereKeyboardInsetsAreNotDelivered() {
        TestOverlayWindowPort windowPort = showOverlayAndTouchItsSession();

        Assert.assertEquals(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
            windowPort.updatedParams.softInputMode);
        Assert.assertEquals(0, windowPort.updatedParams.flags
            & WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);

        windowPort.addedView.dispatchTouchEvent(MotionEvent.obtain(0, 10,
            MotionEvent.ACTION_OUTSIDE, -1, -1, 0));

        Assert.assertEquals(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING,
            windowPort.updatedParams.softInputMode);
        Assert.assertNotEquals(0, windowPort.updatedParams.flags
            & WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
    }

    @Test
    @Config(sdk = 30)
    public void activeInputKeepsTheWindowAnchoredWhereKeyboardInsetsAreDelivered() {
        TestOverlayWindowPort windowPort = showOverlayAndTouchItsSession();

        Assert.assertEquals(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING,
            windowPort.updatedParams.softInputMode);
        Assert.assertNotEquals(0, windowPort.updatedParams.flags
            & WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
    }

    private static TestOverlayWindowPort showOverlayAndTouchItsSession() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        View sessionView = new View(activity);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        originalParent.addView(sessionView, new FrameLayout.LayoutParams(100, 100));

        overlay.show(originalParent, null, null, null, sessionView, null, 500);
        activity.setContentView(windowPort.addedView);
        windowPort.addedView.measure(
            View.MeasureSpec.makeMeasureSpec(120, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY));
        windowPort.addedView.layout(0, 0, 120, 500);
        windowPort.addedView.dispatchTouchEvent(MotionEvent.obtain(0, 0,
            MotionEvent.ACTION_DOWN, 10, 10, 0));
        return windowPort;
    }

    @Test
    public void showRejectsAViewWithoutAViewGroupParent() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Object[][] cases = {
            {"session view without parent", true},
            {"extra keys view without parent", false}
        };

        for (Object[] testCase : cases) {
            boolean sessionViewIsParentless = (Boolean) testCase[1];
            FrameLayout attachedParent = new FrameLayout(activity);
            View attachedView = new View(activity);
            View parentlessView = new View(activity);
            attachedParent.addView(attachedView, new FrameLayout.LayoutParams(100, 40));
            View sessionView = sessionViewIsParentless ? parentlessView : attachedView;
            View extraKeysView = sessionViewIsParentless ? attachedView : parentlessView;
            TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
            TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);

            try {
                overlay.show(attachedParent, null, null, null, sessionView, null, 500);
                Assert.fail(testCase[0] + ": show must throw");
            } catch (IllegalArgumentException expected) {
                Assert.assertEquals("Overlay views must have a ViewGroup parent",
                    expected.getMessage());
            }
            Assert.assertFalse(testCase[0] + ": overlay must not be showing", overlay.isShowing());
            Assert.assertNull(testCase[0] + ": no window may be added", windowPort.addedView);
        }
    }

    @Test
    public void showWithoutExtraKeysViewShowsTheSessionAlone() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout host = new FrameLayout(activity);
        FrameLayout originalParent = new FrameLayout(activity);
        host.addView(originalParent, new FrameLayout.LayoutParams(120, 500));
        View sessionView = new View(activity);
        originalParent.addView(sessionView, new FrameLayout.LayoutParams(120, 80));
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);

        overlay.show(originalParent, null, null, null, sessionView, null, 500);

        Assert.assertTrue(overlay.isShowing());
        Assert.assertNotNull(windowPort.addedView);
        ViewGroup overlayRoot = (ViewGroup) windowPort.addedView;
        Assert.assertEquals(1, overlayRoot.getChildCount());
        Assert.assertSame(originalParent, overlayRoot.getChildAt(0));
        Assert.assertSame(originalParent, sessionView.getParent());
    }
}
