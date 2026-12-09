package com.termux.app.browser;

import com.termux.app.settingslink.SettingsLinkRouter;
import com.termux.app.settingslink.SettingsLinkTarget;

import org.junit.Assert;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class BrowserSettingsLinkNavigationTest {

    private static final String SETTINGS_URL =
        "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings";
    private static final String MALFORMED_URL =
        "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=unknown";
    private static final String PLAIN_RELEASE_URL =
        "https://github.com/HiromiShikata/termux-app/releases/latest";

    private static final class RecordingHost implements SettingsLinkRouter.Host {
        final List<String> calls = new ArrayList<>();

        @Override
        public void openTarget(SettingsLinkTarget target, Map<String, String> parameters) {
            calls.add("open");
        }

        @Override
        public void startAppUpdate() {
            calls.add("update");
        }

        @Override
        public void reportMalformedLink(String url, String reason) {
            calls.add("malformed");
        }
    }

    private BrowserSettingsLinkNavigation navigation(RecordingHost host) {
        return new BrowserSettingsLinkNavigation(new SettingsLinkRouter(host, 100));
    }

    @Test
    public void oneCallbackPerTapRoutesEachTapAfterNavigationStarts() {
        RecordingHost host = new RecordingHost();
        BrowserSettingsLinkNavigation navigation = navigation(host);

        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        navigation.onNavigationStarted();
        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        Assert.assertEquals(2, host.calls.size());
    }

    @Test
    public void twoCallbacksForOneTapRouteThenSuppressDuplicate() {
        RecordingHost host = new RecordingHost();
        BrowserSettingsLinkNavigation navigation = navigation(host);

        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        Assert.assertEquals(BrowserVisitedHistoryDecision.DUPLICATE_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        Assert.assertEquals(1, host.calls.size());
    }

    @Test
    public void overrideThenHistoryDuplicateRoutesOnce() {
        RecordingHost host = new RecordingHost();
        BrowserSettingsLinkNavigation navigation = navigation(host);

        Assert.assertTrue(navigation.consumeOverrideUrlLoading(SETTINGS_URL));
        Assert.assertEquals(BrowserVisitedHistoryDecision.DUPLICATE_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        Assert.assertEquals(1, host.calls.size());
    }

    @Test
    public void repeatedOverrideTapsAreEachRouted() {
        RecordingHost host = new RecordingHost();
        BrowserSettingsLinkNavigation navigation = navigation(host);

        Assert.assertTrue(navigation.consumeOverrideUrlLoading(SETTINGS_URL));
        Assert.assertTrue(navigation.consumeOverrideUrlLoading(SETTINGS_URL));
        Assert.assertEquals(2, host.calls.size());
    }

    @Test
    public void historyTapAfterNavigationStartsRoutesAgain() {
        RecordingHost host = new RecordingHost();
        BrowserSettingsLinkNavigation navigation = navigation(host);

        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        navigation.onNavigationStarted();
        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        Assert.assertEquals(2, host.calls.size());
    }

    @Test
    public void nonSettingsHistoryClearsPendingUrl() {
        RecordingHost host = new RecordingHost();
        BrowserSettingsLinkNavigation navigation = navigation(host);

        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        Assert.assertEquals(BrowserVisitedHistoryDecision.NOT_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(PLAIN_RELEASE_URL));
        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
    }

    @Test
    public void trimmedUrlsAreEqualForDuplicateCheck() {
        RecordingHost host = new RecordingHost();
        BrowserSettingsLinkNavigation navigation = navigation(host);

        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(" " + SETTINGS_URL));
        Assert.assertEquals(BrowserVisitedHistoryDecision.DUPLICATE_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        Assert.assertEquals(1, host.calls.size());
    }

    @Test
    public void nullIsNotSettingsLink() {
        RecordingHost host = new RecordingHost();
        BrowserSettingsLinkNavigation navigation = navigation(host);

        Assert.assertEquals(BrowserVisitedHistoryDecision.NOT_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(null));
        Assert.assertFalse(navigation.consumeOverrideUrlLoading(null));
        Assert.assertTrue(host.calls.isEmpty());
    }

    @Test
    public void overrideDoesNotRouteAnOrdinaryUrl() {
        RecordingHost host = new RecordingHost();
        BrowserSettingsLinkNavigation navigation = navigation(host);

        Assert.assertFalse(navigation.consumeOverrideUrlLoading(PLAIN_RELEASE_URL));
        Assert.assertTrue(host.calls.isEmpty());
    }

    @Test
    public void malformedHistoryRoutesAndReportsOnce() {
        RecordingHost host = new RecordingHost();
        BrowserSettingsLinkNavigation navigation = navigation(host);

        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(MALFORMED_URL));
        Assert.assertEquals(1, host.calls.size());
        Assert.assertEquals("malformed", host.calls.get(0));
    }
}
