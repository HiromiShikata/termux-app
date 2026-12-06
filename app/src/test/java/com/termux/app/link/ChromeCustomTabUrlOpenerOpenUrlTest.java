package com.termux.app.link;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.net.Uri;

import androidx.browser.customtabs.CustomTabsIntent;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowPackageManager;

@RunWith(RobolectricTestRunner.class)
public class ChromeCustomTabUrlOpenerOpenUrlTest {

    private static final String URL = "https://example.com/login";

    private static final String CHROME_PACKAGE = "com.android.chrome";

    private static final String CUSTOM_TABS_SERVICE_ACTION = "android.support.customtabs.action.CustomTabsService";

    private static final String PORTRAIT_QUALIFIERS = "w411dp-h891dp-port";

    private static final String LANDSCAPE_QUALIFIERS = "w891dp-h411dp-land";

    public static final class ActivityWithoutAnyViewerForResult extends Activity {
        @Override
        public void startActivityForResult(Intent intent, int requestCode) {
            throw new ActivityNotFoundException("no activity handles " + intent);
        }
    }

    private static Activity buildActivity(String qualifiers) {
        RuntimeEnvironment.setQualifiers(qualifiers);
        return Robolectric.buildActivity(Activity.class).create().get();
    }

    private static void registerChromeWithCustomTabsService(Activity activity) {
        ResolveInfo info = new ResolveInfo();
        info.serviceInfo = new ServiceInfo();
        info.serviceInfo.packageName = CHROME_PACKAGE;
        info.serviceInfo.name = CHROME_PACKAGE + ".CustomTabsConnectionService";
        ShadowPackageManager shadowPackageManager = Shadows.shadowOf(activity.getPackageManager());
        shadowPackageManager.addResolveInfoForIntent(
            new Intent(CUSTOM_TABS_SERVICE_ACTION).setPackage(CHROME_PACKAGE), info);
    }

    @Test
    public void portraitOpensABottomSheetInChromeForResult() {
        Activity activity = buildActivity(PORTRAIT_QUALIFIERS);
        registerChromeWithCustomTabsService(activity);

        new ChromeCustomTabUrlOpener(activity).openUrl(URL);

        ShadowActivity.IntentForResult started = Shadows.shadowOf(activity).getNextStartedActivityForResult();
        Assert.assertNotNull(started);
        Assert.assertEquals(ChromeCustomTabUrlOpener.REQUEST_CODE_OPEN_URL, started.requestCode);
        Assert.assertEquals(Intent.ACTION_VIEW, started.intent.getAction());
        Assert.assertEquals(Uri.parse(URL), started.intent.getData());
        Assert.assertEquals(CHROME_PACKAGE, started.intent.getPackage());
        int windowHeightPx = activity.getResources().getDisplayMetrics().heightPixels;
        Assert.assertEquals((int) (windowHeightPx * ChromeCustomTabUrlOpener.PORTRAIT_SHEET_HEIGHT_RATIO),
            started.intent.getIntExtra(CustomTabsIntent.EXTRA_INITIAL_ACTIVITY_HEIGHT_PX, -1));
        Assert.assertFalse(started.intent.hasExtra(CustomTabsIntent.EXTRA_INITIAL_ACTIVITY_WIDTH_PX));
    }

    @Test
    public void landscapeOpensASideSheetInChromeForResult() {
        Activity activity = buildActivity(LANDSCAPE_QUALIFIERS);
        registerChromeWithCustomTabsService(activity);

        new ChromeCustomTabUrlOpener(activity).openUrl(URL);

        ShadowActivity.IntentForResult started = Shadows.shadowOf(activity).getNextStartedActivityForResult();
        Assert.assertNotNull(started);
        Assert.assertEquals(ChromeCustomTabUrlOpener.REQUEST_CODE_OPEN_URL, started.requestCode);
        Assert.assertEquals(Uri.parse(URL), started.intent.getData());
        Assert.assertEquals(CHROME_PACKAGE, started.intent.getPackage());
        int windowWidthPx = activity.getResources().getDisplayMetrics().widthPixels;
        Assert.assertEquals((int) (windowWidthPx * ChromeCustomTabUrlOpener.LANDSCAPE_SIDE_SHEET_WIDTH_RATIO),
            started.intent.getIntExtra(CustomTabsIntent.EXTRA_INITIAL_ACTIVITY_WIDTH_PX, -1));
        Assert.assertEquals(ChromeCustomTabUrlOpener.SIDE_SHEET_BREAKPOINT_DP,
            started.intent.getIntExtra(CustomTabsIntent.EXTRA_ACTIVITY_SIDE_SHEET_BREAKPOINT_DP, -1));
        Assert.assertFalse(started.intent.hasExtra(CustomTabsIntent.EXTRA_INITIAL_ACTIVITY_HEIGHT_PX));
    }

    @Test
    public void withoutAnyCustomTabsProviderOpensAPlainViewIntentForResult() {
        Activity activity = buildActivity(PORTRAIT_QUALIFIERS);

        new ChromeCustomTabUrlOpener(activity).openUrl(URL);

        ShadowActivity.IntentForResult started = Shadows.shadowOf(activity).getNextStartedActivityForResult();
        Assert.assertNotNull(started);
        Assert.assertEquals(ChromeCustomTabUrlOpener.REQUEST_CODE_OPEN_URL, started.requestCode);
        Assert.assertEquals(Intent.ACTION_VIEW, started.intent.getAction());
        Assert.assertEquals(Uri.parse(URL), started.intent.getData());
        Assert.assertNull(started.intent.getPackage());
        Assert.assertFalse(started.intent.hasExtra(CustomTabsIntent.EXTRA_INITIAL_ACTIVITY_HEIGHT_PX));
        Assert.assertFalse(started.intent.hasExtra(CustomTabsIntent.EXTRA_INITIAL_ACTIVITY_WIDTH_PX));
    }

    @Test
    public void openUrlDoesNotThrowWhenNoActivityCanHandleTheUrl() {
        RuntimeEnvironment.setQualifiers(PORTRAIT_QUALIFIERS);
        Activity activity = Robolectric.buildActivity(ActivityWithoutAnyViewerForResult.class).create().get();

        try {
            new ChromeCustomTabUrlOpener(activity).openUrl(URL);
        } catch (ActivityNotFoundException e) {
            Assert.fail("openUrl must not throw when no activity handles the URL: " + e);
        }
    }
}
