package com.termux.app.link;

import android.content.Intent;
import android.net.Uri;

import androidx.browser.customtabs.CustomTabsIntent;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.Arrays;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class ChromeCustomTabUrlOpenerBuildIntentTest {

    private static final Uri URL = Uri.parse("https://example.com/login?next=1");

    private static final class PortraitCase {
        final String packageName;
        final int windowWidthPx;
        final int windowHeightPx;

        PortraitCase(String packageName, int windowWidthPx, int windowHeightPx) {
            this.packageName = packageName;
            this.windowWidthPx = windowWidthPx;
            this.windowHeightPx = windowHeightPx;
        }
    }

    private static final class LandscapeCase {
        final String packageName;
        final int windowWidthPx;
        final int windowHeightPx;

        LandscapeCase(String packageName, int windowWidthPx, int windowHeightPx) {
            this.packageName = packageName;
            this.windowWidthPx = windowWidthPx;
            this.windowHeightPx = windowHeightPx;
        }
    }

    private static final List<PortraitCase> PORTRAIT_CASES = Arrays.asList(
        new PortraitCase("com.android.chrome", 1080, 2400),
        new PortraitCase("x.provider", 1080, 2400),
        new PortraitCase("com.android.chrome", 720, 1280)
    );

    private static final List<LandscapeCase> LANDSCAPE_CASES = Arrays.asList(
        new LandscapeCase("com.android.chrome", 2400, 1080),
        new LandscapeCase("x.provider", 2400, 1080),
        new LandscapeCase("com.android.chrome", 1280, 720)
    );

    @Test
    public void portraitIntentIsABottomSheetOfSixtyPercentOfTheWindowHeight() {
        for (PortraitCase testCase : PORTRAIT_CASES) {
            Intent intent = ChromeCustomTabUrlOpener.buildIntent(
                URL, testCase.packageName, false, testCase.windowWidthPx, testCase.windowHeightPx);

            String description = testCase.packageName + " " + testCase.windowWidthPx + "x" + testCase.windowHeightPx;
            Assert.assertEquals(description, Intent.ACTION_VIEW, intent.getAction());
            Assert.assertEquals(description, URL, intent.getData());
            Assert.assertEquals(description, testCase.packageName, intent.getPackage());
            Assert.assertEquals(description, (int) (testCase.windowHeightPx * 0.6f),
                intent.getIntExtra(CustomTabsIntent.EXTRA_INITIAL_ACTIVITY_HEIGHT_PX, -1));
            Assert.assertFalse(description, intent.hasExtra(CustomTabsIntent.EXTRA_INITIAL_ACTIVITY_WIDTH_PX));
            Assert.assertTrue(description, CustomTabsIntent.isBackgroundInteractionEnabled(intent));
        }
    }

    @Test
    public void landscapeIntentIsASideSheetOfHalfTheWindowWidth() {
        for (LandscapeCase testCase : LANDSCAPE_CASES) {
            Intent intent = ChromeCustomTabUrlOpener.buildIntent(
                URL, testCase.packageName, true, testCase.windowWidthPx, testCase.windowHeightPx);

            String description = testCase.packageName + " " + testCase.windowWidthPx + "x" + testCase.windowHeightPx;
            Assert.assertEquals(description, Intent.ACTION_VIEW, intent.getAction());
            Assert.assertEquals(description, URL, intent.getData());
            Assert.assertEquals(description, testCase.packageName, intent.getPackage());
            Assert.assertEquals(description, (int) (testCase.windowWidthPx * 0.5f),
                intent.getIntExtra(CustomTabsIntent.EXTRA_INITIAL_ACTIVITY_WIDTH_PX, -1));
            Assert.assertEquals(description, 400,
                intent.getIntExtra(CustomTabsIntent.EXTRA_ACTIVITY_SIDE_SHEET_BREAKPOINT_DP, -1));
            Assert.assertTrue(description, CustomTabsIntent.isBackgroundInteractionEnabled(intent));
        }
    }

    @Test
    public void intentWithoutAPackageIsAPlainViewIntentWithoutCustomTabsExtras() {
        for (boolean landscape : new boolean[]{false, true}) {
            Intent intent = ChromeCustomTabUrlOpener.buildIntent(URL, null, landscape, 1080, 2400);

            Assert.assertEquals(Intent.ACTION_VIEW, intent.getAction());
            Assert.assertEquals(URL, intent.getData());
            Assert.assertNull(intent.getPackage());
            Assert.assertFalse(intent.hasExtra(CustomTabsIntent.EXTRA_INITIAL_ACTIVITY_HEIGHT_PX));
            Assert.assertFalse(intent.hasExtra(CustomTabsIntent.EXTRA_INITIAL_ACTIVITY_WIDTH_PX));
            Assert.assertFalse(intent.hasExtra(CustomTabsIntent.EXTRA_ACTIVITY_SIDE_SHEET_BREAKPOINT_DP));
            Assert.assertFalse(intent.hasExtra(CustomTabsIntent.EXTRA_SESSION));
            Assert.assertFalse(intent.hasExtra(CustomTabsIntent.EXTRA_SESSION_ID));
        }
    }
}
