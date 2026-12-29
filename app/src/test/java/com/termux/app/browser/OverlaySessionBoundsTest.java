package com.termux.app.browser;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class OverlaySessionBoundsTest {

    @Test
    public void computesContentHeightForKeyboardStates() {
        Object[][] cases = {
            {1000, 0, 100, 500, 500},
            {1000, 300, 100, 500, 450},
            {1000, 600, 100, 500, 150},
            {1000, 800, 200, 500, 200}
        };
        for (Object[] testCase : cases) {
            OverlaySessionBounds bounds = OverlaySessionBounds.of(
                (Integer) testCase[0], (Integer) testCase[1], (Integer) testCase[2],
                (Integer) testCase[3]);
            Assert.assertEquals(testCase[4], bounds.getHeightPx());
        }
    }

    @Test
    public void overlayTopEqualsTheTerminalTopOfTheOpenInAppBrowser() {
        float[][] cases = {
            {0, 0, 0, 900, 40, 0.5f},
            {24, 16, 0, 900, 40, 0.5f},
            {80, 48, 0, 1800, 54, 0.5f},
            {80, 48, 60, 1700, 54, 0.3f},
            {80, 0, 0, 1800, 0, 0.7f},
        };
        for (float[] row : cases) {
            int statusBar = (int) row[0], navigationBar = (int) row[1], above = (int) row[2];
            int mainHeight = (int) row[3], divider = (int) row[4];
            float ratio = row[5];
            int rootHeight = statusBar + above + mainHeight + navigationBar;
            int terminalTop = statusBar + above + Math.round((mainHeight - divider) * ratio) + divider;

            int height = OverlaySessionBounds.heightBelowBrowser(
                rootHeight, navigationBar, statusBar + above, mainHeight, divider, ratio);

            Assert.assertEquals(terminalTop, rootHeight - navigationBar - height);
        }
    }

    @Test
    public void addsTheRootTopInsetOfANestedMainContainerWhoseDividerIsHidden() {
        android.app.Activity activity = org.robolectric.Robolectric.buildActivity(
            android.app.Activity.class).setup().get();
        android.widget.FrameLayout root = new android.widget.FrameLayout(activity);
        root.setPadding(0, 24, 0, 16);
        android.widget.FrameLayout parent = new android.widget.FrameLayout(activity);
        root.addView(parent, new android.widget.FrameLayout.LayoutParams(100, 900));
        android.view.View mainContainer = new android.view.View(activity);
        parent.addView(mainContainer, new android.widget.FrameLayout.LayoutParams(100, 800));
        root.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(100, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 100, 1000);

        Assert.assertEquals(24, parent.getTop() + mainContainer.getTop());
        Assert.assertEquals(540, OverlaySessionBounds.heightBelowBrowser(
            root, mainContainer, 40, 0.5f));
    }

    @Test
    public void includesTheRootBottomMarginInTheAvailableHeight() {
        android.app.Activity activity = org.robolectric.Robolectric.buildActivity(
            android.app.Activity.class).setup().get();
        android.widget.FrameLayout root = new android.widget.FrameLayout(activity);
        android.widget.FrameLayout parent = new android.widget.FrameLayout(activity);
        android.widget.FrameLayout.LayoutParams rootParams =
            new android.widget.FrameLayout.LayoutParams(100, 1000);
        rootParams.bottomMargin = 300;
        parent.addView(root, rootParams);
        android.view.View mainContainer = new android.view.View(activity);
        root.addView(mainContainer, new android.widget.FrameLayout.LayoutParams(100, 800));
        root.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(100, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 100, 1000);

        Assert.assertEquals(710, OverlaySessionBounds.heightBelowBrowser(
            root, mainContainer, 40, 0.5f));
    }
}
