package com.termux.app.settingslink;

import org.junit.Assert;
import org.junit.Test;

public class SettingsLinkReleasePageTest {

    @Test
    public void releasePageUrlIsTheCanonicalReleaseUrl() {
        Assert.assertEquals("https://github.com/HiromiShikata/termux-app/releases/latest",
            SettingsLinkReleasePage.URL);
    }
}
