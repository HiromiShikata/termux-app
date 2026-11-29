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
    public void overrideConsumesSettingsLinksAndLeavesOtherUrlsUntouched() {
        String[] urls = new String[] {SETTINGS_URL, MALFORMED_URL, ORDINARY_GITHUB_URL};
        boolean[] expected = new boolean[] {true, true, false};
        for (int index = 0; index < urls.length; index++) {
            RecordingHost host = new RecordingHost();
            Assert.assertEquals(expected[index], navigation(host).consumeOverrideUrlLoading(urls[index]));
            if (index == 2) {
                Assert.assertTrue(host.calls.isEmpty());
            }
        }
    }

    @Test
    public void visitedHistoryHandlesTurboLinksOnceAndRetriesAfterDuplicate() {
        RecordingHost host = new RecordingHost();
        BrowserSettingsLinkNavigation navigation = navigation(host);
        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        Assert.assertEquals(1, host.calls.size());
        Assert.assertEquals(BrowserVisitedHistoryDecision.DUPLICATE_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        Assert.assertEquals(1, host.calls.size());
        Assert.assertEquals(BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        Assert.assertEquals(2, host.calls.size());
        Assert.assertEquals(BrowserVisitedHistoryDecision.NOT_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(ORDINARY_GITHUB_URL));
        Assert.assertEquals(2, host.calls.size());
    }

    @Test
    public void overrideConsumptionSuppressesMatchingHistoryUpdate() {
        RecordingHost host = new RecordingHost();
        BrowserSettingsLinkNavigation navigation = navigation(host);
        Assert.assertTrue(navigation.consumeOverrideUrlLoading(SETTINGS_URL));
        Assert.assertEquals(BrowserVisitedHistoryDecision.DUPLICATE_SETTINGS_LINK,
            navigation.consumeVisitedHistoryUpdate(SETTINGS_URL));
        Assert.assertEquals(1, host.calls.size());
    }
}
