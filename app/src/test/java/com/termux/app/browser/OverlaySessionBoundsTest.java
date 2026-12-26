package com.termux.app.browser;

import org.junit.Assert;
import org.junit.Test;

public class OverlaySessionBoundsTest {

    @Test
    public void computesBottomOffsetAndHeightForKeyboardStates() {
        Object[][] cases = {
            {1000, 0, 100, 0, 500},
            {1000, 0, 600, 0, 600},
            {1000, 300, 100, 300, 450},
            {1000, 600, 100, 600, 150},
            {1000, 800, 200, 800, 200}
        };

        for (Object[] testCase : cases) {
            OverlaySessionBounds bounds = OverlaySessionBounds.of(
                (Integer) testCase[0], (Integer) testCase[1], (Integer) testCase[2]);
            Assert.assertEquals(testCase[3], bounds.getBottomOffsetPx());
            Assert.assertEquals(testCase[4], bounds.getHeightPx());
        }
    }
}
