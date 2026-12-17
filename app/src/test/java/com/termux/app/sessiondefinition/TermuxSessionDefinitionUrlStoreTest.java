package com.termux.app.sessiondefinition;

import android.content.Context;

import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public class TermuxSessionDefinitionUrlStoreTest {

    @Test
    public void rotatedStoredUrlIsPersistedToTheTermuxPreferences() {
        Context appContext = RuntimeEnvironment.getApplication();
        TermuxAppSharedPreferences seedPreferences = TermuxAppSharedPreferences.build(appContext, true);
        seedPreferences.setSessionDefinitionUrl("https://console.example.test:9443/a.json?x=1&k=OLD#frag");
        TermuxSessionDefinitionUrlStore store = new TermuxSessionDefinitionUrlStore(appContext);

        new SessionDefinitionStoredUrlRotator(store)
            .onCurrentAccessTokenReceived("https://console.example.test:9443/b.json", "NEW");

        Assert.assertEquals("https://console.example.test:9443/a.json?x=1&k=NEW#frag",
            TermuxAppSharedPreferences.build(appContext, true).getSessionDefinitionUrl());
        Assert.assertEquals("https://console.example.test:9443/a.json?x=1&k=NEW#frag", store.getStoredUrl());
    }

    @Test
    public void storedUrlIsReadBackTrimmed() {
        Context appContext = RuntimeEnvironment.getApplication();
        TermuxSessionDefinitionUrlStore store = new TermuxSessionDefinitionUrlStore(appContext);

        store.setStoredUrl("  https://console.example.test:9443/a.json?k=VALUE  ");

        Assert.assertEquals("https://console.example.test:9443/a.json?k=VALUE", store.getStoredUrl());
    }
}
