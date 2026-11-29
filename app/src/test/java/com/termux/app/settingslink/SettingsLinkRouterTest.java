package com.termux.app.settingslink;

import org.junit.Assert;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SettingsLinkRouterTest {

    private static final String BASE_URL =
        "https://github.com/HiromiShikata/termux-app/releases/latest#";

    private static final class RecordingHost implements SettingsLinkRouter.Host {
        final List<String> calls = new ArrayList<>();

        @Override
        public void openTarget(SettingsLinkTarget target, Map<String, String> parameters) {
            calls.add("open:" + target.getWireName() + ":" + parameters);
        }

        @Override
        public void startAppUpdate() {
            calls.add("update");
        }

        @Override
        public void reportMalformedLink(String url, String reason) {
            calls.add("malformed:" + url + ":" + reason);
        }
    }

    @Test
    public void routeMakesOnlyTheContractedHostCall() {
        String validSettings = BASE_URL + "hs-termux-open=settings";
        String validUpdate = BASE_URL + "hs-termux-open=settings&min-version-code=120";
        String malformed = BASE_URL + "hs-termux-open=unknown";
        String[] urls = new String[] {"https://example.com/", malformed, validSettings, validUpdate};
        String[] expectedCalls = new String[] {"", "malformed:" + malformed, "open:settings:{}", "update"};
        int[] installedVersions = new int[] {100, 100, 100, 100};
        for (int index = 0; index < urls.length; index++) {
            RecordingHost host = new RecordingHost();
            SettingsLinkRouteResult result = new SettingsLinkRouter(host, installedVersions[index]).route(urls[index]);
            if (index == 0) {
                Assert.assertEquals(SettingsLinkRouteResult.NOT_A_SETTINGS_LINK, result);
                Assert.assertTrue(host.calls.isEmpty());
            } else {
                Assert.assertEquals(SettingsLinkRouteResult.HANDLED, result);
                Assert.assertEquals(1, host.calls.size());
                Assert.assertTrue(host.calls.get(0).startsWith(expectedCalls[index]));
            }
        }
    }
}
