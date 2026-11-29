package com.termux.app.browser;

import com.termux.app.settingslink.SettingsLinkReleasePage;

import org.junit.Assert;
import org.junit.Test;

public class BrowserSettingsLinkInterceptScriptTest {

    @Test
    public void sourceInstallsCapturePhaseSettingsLinkInterception() {
        String source = BrowserSettingsLinkInterceptScript.source();
        String prefix = SettingsLinkReleasePage.URL + "#hs-termux-open=";

        Assert.assertFalse(source.isEmpty());
        Assert.assertTrue(source.contains(prefix));
        Assert.assertTrue(source.contains("addEventListener"));
        Assert.assertTrue(source.contains("true)"));
        Assert.assertTrue(source.contains("preventDefault"));
        Assert.assertTrue(source.contains("stopImmediatePropagation"));
        Assert.assertTrue(source.contains("hsSettingsLinkRouter"));
        Assert.assertTrue(source.contains("postMessage"));
        Assert.assertTrue(source.contains("location.assign"));
        Assert.assertTrue(source.contains("indexOf(\"#\")"));
        Assert.assertFalse(source.contains("location.assign(\"" + SettingsLinkReleasePage.URL + "\")"));
    }
}
