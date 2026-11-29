package com.termux.app.settingslink;

import org.junit.Assert;
import org.junit.Test;

public class SettingsLinkEntryPolicyTest {

    private static final String ORDINARY_URL =
        "https://github.com/HiromiShikata/termux-app/releases";
    private static final String PLAIN_RELEASE_URL =
        "https://github.com/HiromiShikata/termux-app/releases/latest";
    private static final String SETTINGS_URL =
        "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings";
    private static final String SESSION_DEFINITION_URL =
        "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=session-definition-config&url=https%3A%2F%2Fexample.com%2Fx";
    private static final String MALFORMED_URL =
        "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=unknown";

    private static final class PolicyCase {
        final String url;
        final SettingsLinkEntryDecision nonRestoreDecision;
        final SettingsLinkEntryDecision restoreDecision;

        PolicyCase(String url, SettingsLinkEntryDecision nonRestoreDecision,
                   SettingsLinkEntryDecision restoreDecision) {
            this.url = url;
            this.nonRestoreDecision = nonRestoreDecision;
            this.restoreDecision = restoreDecision;
        }
    }

    @Test
    public void decideReturnsTheContractedDecisionForEveryEntryPointAndUrl() {
        PolicyCase[] cases = new PolicyCase[] {
            new PolicyCase(null, SettingsLinkEntryDecision.ALLOW,
                SettingsLinkEntryDecision.ALLOW),
            new PolicyCase(ORDINARY_URL, SettingsLinkEntryDecision.ALLOW,
                SettingsLinkEntryDecision.ALLOW),
            new PolicyCase(PLAIN_RELEASE_URL, SettingsLinkEntryDecision.ALLOW,
                SettingsLinkEntryDecision.ALLOW),
            new PolicyCase(SETTINGS_URL, SettingsLinkEntryDecision.ROUTE_INSTEAD,
                SettingsLinkEntryDecision.DROP_ON_RESTORE),
            new PolicyCase(SESSION_DEFINITION_URL, SettingsLinkEntryDecision.ROUTE_INSTEAD,
                SettingsLinkEntryDecision.DROP_ON_RESTORE),
            new PolicyCase(MALFORMED_URL, SettingsLinkEntryDecision.ROUTE_INSTEAD,
                SettingsLinkEntryDecision.DROP_ON_RESTORE),
            new PolicyCase("http://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings",
                SettingsLinkEntryDecision.ROUTE_INSTEAD, SettingsLinkEntryDecision.DROP_ON_RESTORE),
            new PolicyCase("HTTP://uminoseisaku.com/termux-app/open#hs-termux-open=settings",
                SettingsLinkEntryDecision.ROUTE_INSTEAD, SettingsLinkEntryDecision.DROP_ON_RESTORE),
            new PolicyCase("http://uminoseisaku.com/termux-app/open",
                SettingsLinkEntryDecision.ROUTE_INSTEAD, SettingsLinkEntryDecision.DROP_ON_RESTORE),
            new PolicyCase("https://uminoseisaku.com.evil.example/termux-app/open#hs-termux-open=settings",
                SettingsLinkEntryDecision.ALLOW, SettingsLinkEntryDecision.ALLOW),
            new PolicyCase("https://uminoseisaku.com@evil.example/termux-app/open#hs-termux-open=settings",
                SettingsLinkEntryDecision.ALLOW, SettingsLinkEntryDecision.ALLOW),
            new PolicyCase("https://uminoseisaku.com/other-path#hs-termux-open=settings",
                SettingsLinkEntryDecision.ALLOW, SettingsLinkEntryDecision.ALLOW),
            new PolicyCase("https://uminoseisaku.com/termux-app/openx#hs-termux-open=settings",
                SettingsLinkEntryDecision.ALLOW, SettingsLinkEntryDecision.ALLOW),
            new PolicyCase("https://github.com.evil.example/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings",
                SettingsLinkEntryDecision.ALLOW, SettingsLinkEntryDecision.ALLOW),
            new PolicyCase("http://github.com.evil.example/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings",
                SettingsLinkEntryDecision.ALLOW, SettingsLinkEntryDecision.ALLOW),
            new PolicyCase(" " + SETTINGS_URL + " ", SettingsLinkEntryDecision.ROUTE_INSTEAD,
                SettingsLinkEntryDecision.DROP_ON_RESTORE),
            new PolicyCase("\t" + SETTINGS_URL + "\t", SettingsLinkEntryDecision.ROUTE_INSTEAD,
                SettingsLinkEntryDecision.DROP_ON_RESTORE),
            new PolicyCase("\n" + SETTINGS_URL + "\n", SettingsLinkEntryDecision.ROUTE_INSTEAD,
                SettingsLinkEntryDecision.DROP_ON_RESTORE),
            new PolicyCase(" " + MALFORMED_URL + " ", SettingsLinkEntryDecision.ROUTE_INSTEAD,
                SettingsLinkEntryDecision.DROP_ON_RESTORE),
            new PolicyCase("\t" + MALFORMED_URL + "\t", SettingsLinkEntryDecision.ROUTE_INSTEAD,
                SettingsLinkEntryDecision.DROP_ON_RESTORE),
            new PolicyCase("\n" + MALFORMED_URL + "\n", SettingsLinkEntryDecision.ROUTE_INSTEAD,
                SettingsLinkEntryDecision.DROP_ON_RESTORE)
        };

        for (SettingsLinkEntryPoint entryPoint : SettingsLinkEntryPoint.values()) {
            for (PolicyCase testCase : cases) {
                SettingsLinkEntryDecision expected = entryPoint == SettingsLinkEntryPoint.RESTORE
                    ? testCase.restoreDecision : testCase.nonRestoreDecision;
                Assert.assertEquals(entryPoint + ":" + testCase.url, expected,
                    SettingsLinkEntryPolicy.decide(entryPoint, testCase.url));
            }
        }
    }
}
