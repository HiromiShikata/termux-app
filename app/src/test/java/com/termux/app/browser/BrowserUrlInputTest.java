package com.termux.app.browser;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class BrowserUrlInputTest {

    @Test
    public void keepsAbsoluteUrlWithScheme() {
        Assert.assertEquals(
            "https://github.com/org/repo/issues/123",
            BrowserUrlInput.normalize("https://github.com/org/repo/issues/123"));
    }

    @Test
    public void prependsHttpsForBareDomain() {
        Assert.assertEquals(
            "https://example.com",
            BrowserUrlInput.normalize("example.com"));
    }

    @Test
    public void trimsSurroundingWhitespaceBeforeNormalizing() {
        Assert.assertEquals(
            "https://example.com",
            BrowserUrlInput.normalize("  example.com  "));
    }

    @Test
    public void searchesWhenInputHasNoDot() {
        Assert.assertEquals(
            "https://www.google.com/search?q=termux",
            BrowserUrlInput.normalize("termux"));
    }

    @Test
    public void searchesWhenInputContainsSpace() {
        Assert.assertEquals(
            "https://www.google.com/search?q=termux%20browser",
            BrowserUrlInput.normalize("termux browser"));
    }

    @Test
    public void returnsDefaultUrlForNullInput() {
        Assert.assertEquals(BrowserTab.DEFAULT_URL, BrowserUrlInput.normalize(null));
    }

    @Test
    public void returnsDefaultUrlForBlankInput() {
        Assert.assertEquals(BrowserTab.DEFAULT_URL, BrowserUrlInput.normalize("   "));
    }

    @Test
    public void keepsNonHttpSchemeUntouched() {
        Assert.assertEquals(
            "ftp://example.com/file",
            BrowserUrlInput.normalize("ftp://example.com/file"));
    }

    @Test
    public void normalizesSchemesOnlyAtTheStartOfTheInput() {
        String[][] cases = {
            {
                "github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=session-definition-config&url=https://example.test/path?k=TOKEN",
                "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=session-definition-config&url=https://example.test/path?k=TOKEN"
            },
            {"example.com/?r=https://x", "https://example.com/?r=https://x"},
            {"https://example.com/?r=https://x", "https://example.com/?r=https://x"},
            {"ftp://example.com/file", "ftp://example.com/file"}
        };

        for (String[] testCase : cases) {
            Assert.assertEquals(testCase[0], testCase[1], BrowserUrlInput.normalize(testCase[0]));
        }
    }
}
