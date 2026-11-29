package com.termux.app.browser;

import android.content.Intent;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class BrowserInboundViewUrlTest {

    private static final class SettingsLinkCase {
        final String action;
        final String dataString;
        final String expectedUrl;

        SettingsLinkCase(String action, String dataString, String expectedUrl) {
            this.action = action;
            this.dataString = dataString;
            this.expectedUrl = expectedUrl;
        }
    }

    @Test
    public void httpsMeetViewUrlIsRoutedIntoInAppBrowser() {
        Assert.assertEquals("https://meet.google.com/abc-defg-hij",
            BrowserInboundViewUrl.resolveInAppBrowserUrl(
                Intent.ACTION_VIEW, "https://meet.google.com/abc-defg-hij"));
    }

    @Test
    public void httpMeetViewUrlIsRoutedIntoInAppBrowser() {
        Assert.assertEquals("http://meet.google.com/abc-defg-hij",
            BrowserInboundViewUrl.resolveInAppBrowserUrl(
                Intent.ACTION_VIEW, "http://meet.google.com/abc-defg-hij"));
    }

    @Test
    public void meetHostMatchIsCaseInsensitive() {
        Assert.assertEquals("https://Meet.Google.com/abc-defg-hij",
            BrowserInboundViewUrl.resolveInAppBrowserUrl(
                Intent.ACTION_VIEW, "https://Meet.Google.com/abc-defg-hij"));
    }

    @Test
    public void surroundingWhitespaceIsTrimmedFromTheRoutedUrl() {
        Assert.assertEquals("https://meet.google.com/abc-defg-hij",
            BrowserInboundViewUrl.resolveInAppBrowserUrl(
                Intent.ACTION_VIEW, "  https://meet.google.com/abc-defg-hij  "));
    }

    @Test
    public void nonMeetHostIsNotRouted() {
        Assert.assertNull(BrowserInboundViewUrl.resolveInAppBrowserUrl(
            Intent.ACTION_VIEW, "https://example.com/abc-defg-hij"));
    }

    @Test
    public void meetSubdomainImpersonationIsNotRouted() {
        Assert.assertNull(BrowserInboundViewUrl.resolveInAppBrowserUrl(
            Intent.ACTION_VIEW, "https://meet.google.com.evil.example/abc-defg-hij"));
    }

    @Test
    public void nonViewActionIsNotRouted() {
        Assert.assertNull(BrowserInboundViewUrl.resolveInAppBrowserUrl(
            Intent.ACTION_SEND, "https://meet.google.com/abc-defg-hij"));
    }

    @Test
    public void nonHttpSchemeIsNotRouted() {
        Assert.assertNull(BrowserInboundViewUrl.resolveInAppBrowserUrl(
            Intent.ACTION_VIEW, "meet://meet.google.com/abc-defg-hij"));
    }

    @Test
    public void nullActionYieldsNoRouting() {
        Assert.assertNull(BrowserInboundViewUrl.resolveInAppBrowserUrl(
            null, "https://meet.google.com/abc-defg-hij"));
    }

    @Test
    public void nullOrEmptyDataStringYieldsNoRouting() {
        Assert.assertNull(BrowserInboundViewUrl.resolveInAppBrowserUrl(Intent.ACTION_VIEW, null));
        Assert.assertNull(BrowserInboundViewUrl.resolveInAppBrowserUrl(Intent.ACTION_VIEW, ""));
        Assert.assertNull(BrowserInboundViewUrl.resolveInAppBrowserUrl(Intent.ACTION_VIEW, "   "));
    }

    @Test
    public void uminoseisakuSettingsLinksAreRoutedOnlyForViewAndExactPrefixes() {
        String canonicalUrl = "https://uminoseisaku.com/termux-app/open#hs-termux-open=settings";
        String trailingSlashUrl = "https://uminoseisaku.com/termux-app/open/#hs-termux-open=settings";
        SettingsLinkCase[] cases = new SettingsLinkCase[] {
            new SettingsLinkCase(Intent.ACTION_VIEW, canonicalUrl, canonicalUrl),
            new SettingsLinkCase(Intent.ACTION_VIEW, trailingSlashUrl, trailingSlashUrl),
            new SettingsLinkCase(Intent.ACTION_VIEW, "  " + canonicalUrl + "  ", canonicalUrl),
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "https://uminoseisaku.com.evil.example/termux-app/open#hs-termux-open=settings", null),
            new SettingsLinkCase(Intent.ACTION_SEND, canonicalUrl, null),
            new SettingsLinkCase(Intent.ACTION_SEND, trailingSlashUrl, null),
            new SettingsLinkCase(Intent.ACTION_SEND, "  " + canonicalUrl + "  ", null),
            new SettingsLinkCase(Intent.ACTION_SEND,
                "https://uminoseisaku.com.evil.example/termux-app/open#hs-termux-open=settings", null),
            new SettingsLinkCase(Intent.ACTION_SEND,
                "http://uminoseisaku.com/termux-app/open#hs-termux-open=settings", null),
            new SettingsLinkCase(Intent.ACTION_SEND,
                "HTTP://uminoseisaku.com/termux-app/open", null),
            new SettingsLinkCase(Intent.ACTION_SEND,
                "http://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings", null)
        };
        for (SettingsLinkCase testCase : cases) {
            Assert.assertEquals(testCase.expectedUrl, BrowserInboundViewUrl.resolveInAppBrowserUrl(
                testCase.action, testCase.dataString));
        }
    }

    @Test
    public void uminoseisakuSettingsLinkWithoutFragmentIsHandedOn() {
        String url = "https://uminoseisaku.com/termux-app/open";
        Assert.assertEquals(url, BrowserInboundViewUrl.resolveInAppBrowserUrl(Intent.ACTION_VIEW, url));
    }

    @Test
    public void uminoseisakuHostMatchIsCaseInsensitiveAndLookAlikesAreRejected() {
        SettingsLinkCase[] cases = new SettingsLinkCase[] {
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "https://UMINOSEISAKU.com/termux-app/open#hs-termux-open=settings",
                "https://UMINOSEISAKU.com/termux-app/open#hs-termux-open=settings"),
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "https://UMINOSEISAKU.com/termux-app/open/#hs-termux-open=settings",
                "https://UMINOSEISAKU.com/termux-app/open/#hs-termux-open=settings"),
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "https://Uminoseisaku.Com/termux-app/open#hs-termux-open=settings",
                "https://Uminoseisaku.Com/termux-app/open#hs-termux-open=settings"),
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "https://Uminoseisaku.Com/termux-app/open/#hs-termux-open=settings",
                "https://Uminoseisaku.Com/termux-app/open/#hs-termux-open=settings"),
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "https://uminoseisaku.com.evil.example/termux-app/open#hs-termux-open=settings", null),
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "https://uminoseisaku.com@evil.example/termux-app/open#hs-termux-open=settings", null),
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "http://UMINOSEISAKU.com/termux-app/open#hs-termux-open=settings",
                "http://UMINOSEISAKU.com/termux-app/open#hs-termux-open=settings"),
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "HTTP://uminoseisaku.com/termux-app/open",
                "HTTP://uminoseisaku.com/termux-app/open"),
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "  http://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings  ",
                "http://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings"),
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "https://github.com.evil.example/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings", null),
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "http://github.com.evil.example/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings", null),
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "https://uminoseisaku.com/other-path#hs-termux-open=settings", null),
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "https://uminoseisaku.com/termux-app/openx#hs-termux-open=settings", null),
            new SettingsLinkCase(Intent.ACTION_VIEW,
                "https://uminoseisaku.com@evil.example/termux-app/open#hs-termux-open=settings", null)
        };
        for (SettingsLinkCase testCase : cases) {
            Assert.assertEquals(testCase.expectedUrl, BrowserInboundViewUrl.resolveInAppBrowserUrl(
                testCase.action, testCase.dataString));
        }
    }
}
