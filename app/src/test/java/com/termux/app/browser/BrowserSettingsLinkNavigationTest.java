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
    private static final String ORDINARY_GITHUB_URL = "https://github.com/HiromiShikata/termux-app/releases";
    private static final String MALFORMED_URL =
        "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=unknown";

    private static final class FakeClock implements BrowserSettingsLinkNavigation.Clock {
        private long timeMillis;

        void setTimeMillis(long timeMillis) {
            this.timeMillis = timeMillis;
        }

        @Override
        public long nowMillis() {
            return timeMillis;
        }
    }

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

    private BrowserSettingsLinkNavigation navigation(RecordingHost host, FakeClock clock) {
        return new BrowserSettingsLinkNavigation(new SettingsLinkRouter(host, 100), clock);
    }

    @Test
    public void historyRoutesSeparateTapsAfterTheDuplicateWindow() {
        RecordingHost host = new RecordingHost();
        FakeClock clock = new FakeClock();
        BrowserSettingsLinkNavigation navigation = navigation(host, clock);

        clock.setTimeMillis(0);
        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        clock.setTimeMillis(1000);
        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        Assert.assertEquals(2, host.calls.size());
    }

    @Test
    public void historySuppressesTheSecondCallbackWithinTheDuplicateWindow() {
        RecordingHost host = new RecordingHost();
        FakeClock clock = new FakeClock();
        BrowserSettingsLinkNavigation navigation = navigation(host, clock);

        clock.setTimeMillis(0);
        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        clock.setTimeMillis(0);
        Assert.assertEquals(BrowserVisitedHistoryDecision.DUPLICATE_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        clock.setTimeMillis(2000);
        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        Assert.assertEquals(2, host.calls.size());
    }

    @Test
    public void overrideRoutesAndHistorySuppressesItsDuplicate() {
        RecordingHost host = new RecordingHost();
        FakeClock clock = new FakeClock();
        BrowserSettingsLinkNavigation navigation = navigation(host, clock);

        clock.setTimeMillis(0);
        Assert.assertTrue(navigation.consumeOverrideUrlLoading(SETTINGS_URL));
        clock.setTimeMillis(100);
        Assert.assertEquals(BrowserVisitedHistoryDecision.DUPLICATE_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        clock.setTimeMillis(3000);
        Assert.assertTrue(navigation.consumeOverrideUrlLoading(SETTINGS_URL));
        Assert.assertEquals(2, host.calls.size());
    }

    @Test
    public void nonSettingsHistoryForgetsTheRememberedLink() {
        RecordingHost host = new RecordingHost();
        FakeClock clock = new FakeClock();
        BrowserSettingsLinkNavigation navigation = navigation(host, clock);

        clock.setTimeMillis(0);
        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        clock.setTimeMillis(100);
        Assert.assertEquals(BrowserVisitedHistoryDecision.NOT_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(ORDINARY_GITHUB_URL));
        clock.setTimeMillis(200);
        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
    }

    @Test
    public void nullHistoryAndOverrideAreNotSettingsLinks() {
        RecordingHost host = new RecordingHost();
        FakeClock clock = new FakeClock();
        BrowserSettingsLinkNavigation navigation = navigation(host, clock);

        Assert.assertEquals(BrowserVisitedHistoryDecision.NOT_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(null));
        Assert.assertFalse(navigation.consumeOverrideUrlLoading(null));
        Assert.assertTrue(host.calls.isEmpty());
    }

    @Test
    public void overrideDoesNotRouteAnOrdinaryUrl() {
        RecordingHost host = new RecordingHost();
        FakeClock clock = new FakeClock();
        BrowserSettingsLinkNavigation navigation = navigation(host, clock);

        Assert.assertFalse(navigation.consumeOverrideUrlLoading(ORDINARY_GITHUB_URL));
        Assert.assertTrue(host.calls.isEmpty());
    }

    @Test
    public void malformedHistoryRoutesAndReportsOnce() {
        RecordingHost host = new RecordingHost();
        FakeClock clock = new FakeClock();
        BrowserSettingsLinkNavigation navigation = navigation(host, clock);

        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(MALFORMED_URL));
        Assert.assertEquals(1, host.calls.size());
        Assert.assertEquals("malformed", host.calls.get(0));
    }

    @Test
    public void malformedOverrideRoutes() {
        RecordingHost host = new RecordingHost();
        FakeClock clock = new FakeClock();
        BrowserSettingsLinkNavigation navigation = navigation(host, clock);

        Assert.assertTrue(navigation.consumeOverrideUrlLoading(MALFORMED_URL));
        Assert.assertEquals(1, host.calls.size());
        Assert.assertEquals("malformed", host.calls.get(0));
    }

    @Test
    public void oneArgumentConstructorRoutesASettingsLink() {
        RecordingHost host = new RecordingHost();
        BrowserSettingsLinkNavigation navigation =
            new BrowserSettingsLinkNavigation(new SettingsLinkRouter(host, 100));

        Assert.assertTrue(navigation.consumeOverrideUrlLoading(SETTINGS_URL));
        Assert.assertEquals(1, host.calls.size());
    }
}
