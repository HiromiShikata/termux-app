package com.termux.app.link;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;
import android.net.Uri;

import com.termux.app.browser.OpenTagBrowserController;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.shadows.ShadowPackageManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class OpenTagUrlNativeAppOpenerTest {

    private static final String SESSION_HANDLE = "session-handle-1";

    private static final String SESSION_NAME = "session-name-1";

    private static final String CHROME_PACKAGE = "com.android.chrome";

    private static final String GOOGLE_DRIVE_PACKAGE = "com.google.android.apps.docs";

    private static final String GOOGLE_SHEETS_PACKAGE = "com.google.android.apps.docs.editors.sheets";

    private static final String SLACK_PACKAGE = "com.Slack";

    private static final String DRIVE_URL = "https://drive.google.com/file/d/abc123/view";

    private static final String SHEETS_URL = "https://docs.google.com/spreadsheets/d/test";

    private static final String SLACK_THREAD_URL = "https://a-workspace.slack.com/archives/C01ABCDEFGH/p1700000000000000"
        + "?thread_ts=1700000000.000000&cid=C01ABCDEFGH";

    private static final class NativeAppUrlCase {
        final String url;
        final String nativeAppPackage;
        final boolean nativeAppInstalled;

        NativeAppUrlCase(String url, String nativeAppPackage, boolean nativeAppInstalled) {
            this.url = url;
            this.nativeAppPackage = nativeAppPackage;
            this.nativeAppInstalled = nativeAppInstalled;
        }
    }

    private static final List<NativeAppUrlCase> NATIVE_APP_URL_CASES = Arrays.asList(
        new NativeAppUrlCase(DRIVE_URL, GOOGLE_DRIVE_PACKAGE, false),
        new NativeAppUrlCase(DRIVE_URL, GOOGLE_DRIVE_PACKAGE, true),
        new NativeAppUrlCase(SHEETS_URL, GOOGLE_SHEETS_PACKAGE, false),
        new NativeAppUrlCase(SHEETS_URL, GOOGLE_SHEETS_PACKAGE, true),
        new NativeAppUrlCase(SLACK_THREAD_URL, SLACK_PACKAGE, false),
        new NativeAppUrlCase(SLACK_THREAD_URL, SLACK_PACKAGE, true)
    );

    private static final List<String> URLS_WITHOUT_A_NATIVE_APP_TARGET = Arrays.asList(
        "https://example.com/",
        "https://example.org/path?query=1",
        "https://github.com/HiromiShikata/termux-app/pull/1"
    );

    private final List<String> mUrlsOpenedInTheInAppBrowser = new ArrayList<>();

    private final List<String> mSessionHandlesOpenedInTheInAppBrowser = new ArrayList<>();

    private OpenTagUrlNativeAppOpener openerFor(Context context) {
        return new OpenTagUrlNativeAppOpener(context, (sessionHandle, url) -> {
            mSessionHandlesOpenedInTheInAppBrowser.add(sessionHandle);
            mUrlsOpenedInTheInAppBrowser.add(url);
        });
    }

    private static void installApplicationFor(Context context, String url, String packageName) {
        ResolveInfo info = new ResolveInfo();
        info.activityInfo = new ActivityInfo();
        info.activityInfo.packageName = packageName;
        info.activityInfo.name = packageName + ".Main";
        info.activityInfo.applicationInfo = new ApplicationInfo();
        info.activityInfo.applicationInfo.packageName = packageName;
        ShadowPackageManager shadowPM = Shadows.shadowOf(context.getPackageManager());
        shadowPM.addResolveInfoForIntent(
            new Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(packageName),
            info);
    }

    private void clearInAppBrowserRecords() {
        mUrlsOpenedInTheInAppBrowser.clear();
        mSessionHandlesOpenedInTheInAppBrowser.clear();
    }

    @Test
    public void nativeAppUrlStartsNoActivityAndOpensNoInAppTabWhenChromeIsInstalled() {
        Context context = RuntimeEnvironment.getApplication();
        ShadowApplication shadowApplication = Shadows.shadowOf((Application) context);

        for (NativeAppUrlCase testCase : NATIVE_APP_URL_CASES) {
            clearInAppBrowserRecords();
            installApplicationFor(context, testCase.url, CHROME_PACKAGE);
            if (testCase.nativeAppInstalled) {
                installApplicationFor(context, testCase.url, testCase.nativeAppPackage);
            }

            openerFor(context).openUrlInTabForSession(SESSION_HANDLE, testCase.url);

            String description = testCase.url + " with native app installed=" + testCase.nativeAppInstalled;
            Assert.assertTrue("no in-app tab must open for " + description,
                mUrlsOpenedInTheInAppBrowser.isEmpty());
            Assert.assertNull("no activity must start for " + description,
                shadowApplication.getNextStartedActivity());
        }
    }

    @Test
    public void nativeAppUrlStartsNoActivityAndOpensNoInAppTabWhenNothingIsInstalled() {
        Context context = RuntimeEnvironment.getApplication();
        ShadowApplication shadowApplication = Shadows.shadowOf((Application) context);
        List<String> nativeAppUrls = Arrays.asList(DRIVE_URL, SHEETS_URL, SLACK_THREAD_URL);

        for (String url : nativeAppUrls) {
            clearInAppBrowserRecords();

            openerFor(context).openUrlInTabForSession(SESSION_HANDLE, url);

            Assert.assertTrue("no in-app tab must open for " + url,
                mUrlsOpenedInTheInAppBrowser.isEmpty());
            Assert.assertNull("no activity must start for " + url,
                shadowApplication.getNextStartedActivity());
        }
    }

    @Test
    public void urlWithoutNativeAppTargetOpensInTheInAppBrowserForTheSameSessionAndStartsNoActivity() {
        Context context = RuntimeEnvironment.getApplication();
        ShadowApplication shadowApplication = Shadows.shadowOf((Application) context);

        for (String url : URLS_WITHOUT_A_NATIVE_APP_TARGET) {
            clearInAppBrowserRecords();
            installApplicationFor(context, url, CHROME_PACKAGE);

            openerFor(context).openUrlInTabForSession(SESSION_HANDLE, url);

            Assert.assertEquals("in-app tab URL for " + url,
                Collections.singletonList(url), mUrlsOpenedInTheInAppBrowser);
            Assert.assertEquals("in-app tab session handle for " + url,
                Collections.singletonList(SESSION_HANDLE), mSessionHandlesOpenedInTheInAppBrowser);
            Assert.assertNull("no activity must start for " + url,
                shadowApplication.getNextStartedActivity());
        }
    }

    @Test
    public void nativeAppUrlIsOpenedOnlyOnceWhenTheSameOpenTagIsScannedAgain() {
        Context context = RuntimeEnvironment.getApplication();
        TermuxAppSharedPreferences preferences = TermuxAppSharedPreferences.build(context, true);
        preferences.setOpenTagAutoOpenEnabled(true);
        OpenTagUrlNativeAppOpener nativeAppOpener = openerFor(context);
        List<String> invokedUrls = new ArrayList<>();
        OpenTagBrowserController controller = new OpenTagBrowserController(preferences, (sessionHandle, url) -> {
            invokedUrls.add(url);
            nativeAppOpener.openUrlInTabForSession(sessionHandle, url);
        });
        String screenText = "<open>" + SHEETS_URL + "</open>";

        controller.onSessionTextChanged(SESSION_NAME, SESSION_HANDLE, screenText, true);
        controller.onSessionTextChanged(SESSION_NAME, SESSION_HANDLE, screenText, true);

        Assert.assertEquals("the opener must be invoked once for " + SHEETS_URL,
            Collections.singletonList(SHEETS_URL), invokedUrls);
    }

    @Test
    public void nonGoogleUrlOpensInTheInAppBrowserForTheSameSession() {
        Context context = RuntimeEnvironment.getApplication();
        ShadowApplication shadowApplication = Shadows.shadowOf((Application) context);
        String url = "https://github.com/HiromiShikata/termux-app/pull/1";

        openerFor(context).openUrlInTabForSession(SESSION_HANDLE, url);

        Assert.assertEquals(java.util.Collections.singletonList(url), mUrlsOpenedInTheInAppBrowser);
        Assert.assertEquals(java.util.Collections.singletonList(SESSION_HANDLE),
            mSessionHandlesOpenedInTheInAppBrowser);
        Assert.assertNull(shadowApplication.getNextStartedActivity());
    }
}
