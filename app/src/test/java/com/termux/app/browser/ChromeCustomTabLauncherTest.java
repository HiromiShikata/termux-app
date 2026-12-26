package com.termux.app.browser;

import android.app.Activity;
import android.content.Intent;

import androidx.browser.customtabs.CustomTabsCallback;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;

@RunWith(RobolectricTestRunner.class)
public class ChromeCustomTabLauncherTest {

    @Test
    public void buildsChromeFullScreenIntentWithNullableSession() {
        Intent intent = ChromeCustomTabLauncher.buildFullScreenIntent(
            "https://example.com/path", null);

        Assert.assertEquals(Intent.ACTION_VIEW, intent.getAction());
        Assert.assertEquals("https://example.com/path", intent.getDataString());
        Assert.assertEquals("com.android.chrome", intent.getPackage());
    }

    @Test
    public void visibilityCallbackMapsOnlyShownAndHiddenEvents() {
        AtomicInteger shown = new AtomicInteger();
        AtomicInteger hidden = new AtomicInteger();
        CustomTabsCallback callback = ChromeCustomTabLauncher.visibilityCallback(
            new ChromeCustomTabLauncher.TabVisibilityListener() {
                @Override
                public void onTabShown() {
                    shown.incrementAndGet();
                }

                @Override
                public void onTabHidden() {
                    hidden.incrementAndGet();
                }
            });

        callback.onNavigationEvent(CustomTabsCallback.TAB_SHOWN, null);
        callback.onNavigationEvent(CustomTabsCallback.TAB_HIDDEN, null);
        callback.onNavigationEvent(CustomTabsCallback.NAVIGATION_FINISHED, null);

        Assert.assertEquals(1, shown.get());
        Assert.assertEquals(1, hidden.get());
    }

    @Test
    public void unbindableChromeServiceFallsBackWithoutCallingVisibilityListener() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        AtomicInteger callbacks = new AtomicInteger();
        ChromeCustomTabLauncher launcher = new ChromeCustomTabLauncher(activity,
            new ChromeCustomTabLauncher.TabVisibilityListener() {
                @Override
                public void onTabShown() {
                    callbacks.incrementAndGet();
                }

                @Override
                public void onTabHidden() {
                    callbacks.incrementAndGet();
                }
            });

        launcher.open(activity, "https://example.com/fallback");

        Intent launchedIntent = Shadows.shadowOf(activity).getNextStartedActivity();
        Assert.assertEquals(Intent.ACTION_VIEW, launchedIntent.getAction());
        Assert.assertEquals("https://example.com/fallback", launchedIntent.getDataString());
        Assert.assertNull(launchedIntent.getPackage());
        Assert.assertEquals(0, callbacks.get());
        launcher.dispose();
    }
}
