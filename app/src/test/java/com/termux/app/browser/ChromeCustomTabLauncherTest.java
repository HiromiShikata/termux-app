package com.termux.app.browser;

import android.app.Activity;
import android.content.Intent;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;

@RunWith(RobolectricTestRunner.class)
public class ChromeCustomTabLauncherTest {

    @Test
    public void buildsChromeCustomTabIntentForEachUrl() {
        String[][] cases = {
            {"https://example.com/path", "https://example.com/path"},
            {"https://example.com/search?q=term", "https://example.com/search?q=term"}
        };

        for (String[] testCase : cases) {
            Intent intent = ChromeCustomTabLauncher.buildFullScreenIntent(testCase[0]);
            Assert.assertEquals(Intent.ACTION_VIEW, intent.getAction());
            Assert.assertEquals(testCase[1], intent.getDataString());
            Assert.assertEquals("com.android.chrome", intent.getPackage());
        }
    }

    @Test
    public void launchesBuiltIntentFromActivity() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();

        ChromeCustomTabLauncher.launch(activity, "https://example.com/launch");

        Intent launchedIntent = Shadows.shadowOf(activity).getNextStartedActivity();
        Assert.assertEquals(Intent.ACTION_VIEW, launchedIntent.getAction());
        Assert.assertEquals("https://example.com/launch", launchedIntent.getDataString());
        Assert.assertEquals("com.android.chrome", launchedIntent.getPackage());
    }
}
