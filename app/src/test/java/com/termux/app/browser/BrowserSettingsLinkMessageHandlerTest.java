package com.termux.app.browser;

import com.termux.app.settingslink.SettingsLinkRouter;
import com.termux.app.settingslink.SettingsLinkTarget;

import org.junit.Assert;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class BrowserSettingsLinkMessageHandlerTest {

    private static final String SETTINGS_URL =
        "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings";
    private static final String MALFORMED_URL =
        "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=unknown";

    private static final class RecordingHost implements SettingsLinkRouter.Host {
        final List<SettingsLinkTarget> openedTargets = new ArrayList<>();
        final List<String> malformedUrls = new ArrayList<>();

        @Override
        public void openTarget(SettingsLinkTarget target, Map<String, String> parameters) {
            openedTargets.add(target);
        }

        @Override
        public void startAppUpdate() {
        }

        @Override
        public void reportMalformedLink(String url, String reason) {
            malformedUrls.add(url);
        }
    }

    private BrowserSettingsLinkMessageHandler handler(RecordingHost host) {
        return new BrowserSettingsLinkMessageHandler(new SettingsLinkRouter(host, 100));
    }

    @Test
    public void handleRoutesOrIgnoresEachContractedMessage() {
        MessageCase[] cases = new MessageCase[] {
            new MessageCase(SETTINGS_URL, SettingsLinkTarget.SETTINGS, false),
            new MessageCase("https://example.test/page", null, false),
            new MessageCase(null, null, false),
            new MessageCase(MALFORMED_URL, null, true)
        };

        for (MessageCase testCase : cases) {
            RecordingHost host = new RecordingHost();

            handler(host).handle(testCase.message);

            Assert.assertEquals(testCase.message, testCase.expectedTarget == null ? 0 : 1,
                host.openedTargets.size());
            if (testCase.expectedTarget != null) {
                Assert.assertEquals(testCase.expectedTarget, host.openedTargets.get(0));
            }
            Assert.assertEquals(testCase.message, testCase.expectedMalformed ? 1 : 0,
                host.malformedUrls.size());
            if (testCase.expectedMalformed) {
                Assert.assertEquals(testCase.message, host.malformedUrls.get(0));
            }
        }
    }

    private static final class MessageCase {
        final String message;
        final SettingsLinkTarget expectedTarget;
        final boolean expectedMalformed;

        MessageCase(String message, SettingsLinkTarget expectedTarget, boolean expectedMalformed) {
            this.message = message;
            this.expectedTarget = expectedTarget;
            this.expectedMalformed = expectedMalformed;
        }
    }
}
