package com.termux.app.settingslink;

import org.junit.Assert;
import org.junit.Test;

public class SettingsLinkUpdateGateTest {

    private static final class GateCase {
        final Integer minimumVersionCode;
        final int installedVersionCode;
        final SettingsLinkAction expectedAction;

        GateCase(Integer minimumVersionCode, int installedVersionCode,
                 SettingsLinkAction expectedAction) {
            this.minimumVersionCode = minimumVersionCode;
            this.installedVersionCode = installedVersionCode;
            this.expectedAction = expectedAction;
        }
    }

    @Test
    public void decideSelectsUpdateOnlyForHigherMinimumVersion() {
        GateCase[] cases = new GateCase[] {
            new GateCase(120, 119, SettingsLinkAction.START_APP_UPDATE),
            new GateCase(120, 120, SettingsLinkAction.OPEN_TARGET),
            new GateCase(120, 121, SettingsLinkAction.OPEN_TARGET),
            new GateCase(null, 120, SettingsLinkAction.OPEN_TARGET)
        };
        for (GateCase testCase : cases) {
            Assert.assertEquals(testCase.expectedAction,
                SettingsLinkUpdateGate.decide(testCase.minimumVersionCode, testCase.installedVersionCode));
        }
    }
}
