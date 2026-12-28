package com.termux.app.browser;

import org.junit.Assert;
import org.junit.Test;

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
    public void computesHeightBelowBrowserUsingRootPaddingAndDivider() {
        Assert.assertEquals(340, OverlaySessionBounds.heightBelowBrowser(
            1000, 20, 100, 600, 10, 0.5f));
    }
}
