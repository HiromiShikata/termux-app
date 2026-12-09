package com.termux.app.browser;

import org.junit.Assert;
import org.junit.Test;

public class BrowserAddressBarTargetTest {

    @Test
    public void resolvesNormalizedAddressBarTargets() {
        AddressBarCase[] cases = {
            new AddressBarCase(
                "github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings",
                true,
                "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings"),
            new AddressBarCase(
                "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings",
                true,
                "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings"),
            new AddressBarCase("https://example.test/page", false, "https://example.test/page"),
            new AddressBarCase(
                "https://github.com/HiromiShikata/termux-app/releases/latest",
                false,
                "https://github.com/HiromiShikata/termux-app/releases/latest"),
            new AddressBarCase(
                "github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=session-definition-config&url=https://example.test/path?k=TOKEN",
                true,
                "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=session-definition-config&url=https://example.test/path?k=TOKEN"),
            new AddressBarCase(
                "https://example.test/page?r=https://x",
                false,
                "https://example.test/page?r=https://x")
        };

        for (AddressBarCase testCase : cases) {
            BrowserAddressBarTarget target = BrowserAddressBarTarget.resolve(testCase.input);
            Assert.assertEquals(testCase.input, testCase.expectedIsSettingsLink,
                target.isSettingsLink());
            Assert.assertEquals(testCase.input, testCase.expectedUrl, target.getUrl());
        }
    }

    private static final class AddressBarCase {
        private final String input;
        private final boolean expectedIsSettingsLink;
        private final String expectedUrl;

        private AddressBarCase(String input, boolean expectedIsSettingsLink, String expectedUrl) {
            this.input = input;
            this.expectedIsSettingsLink = expectedIsSettingsLink;
            this.expectedUrl = expectedUrl;
        }
    }
}
