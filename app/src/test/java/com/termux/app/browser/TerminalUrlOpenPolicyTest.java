package com.termux.app.browser;

import org.junit.Assert;
import org.junit.Test;

public class TerminalUrlOpenPolicyTest {

    @Test
    public void returnsActionForOverlayPermissionState() {
        Object[][] cases = {
            {true, TerminalUrlOpenPolicy.TerminalUrlOpenAction.OPEN_CUSTOM_TAB_WITH_SESSION_OVERLAY},
            {false, TerminalUrlOpenPolicy.TerminalUrlOpenAction.REQUEST_OVERLAY_PERMISSION_THEN_OPEN_CUSTOM_TAB}
        };

        for (Object[] testCase : cases) {
            Assert.assertEquals(testCase[1],
                TerminalUrlOpenPolicy.actionFor((Boolean) testCase[0]));
        }
    }
}
