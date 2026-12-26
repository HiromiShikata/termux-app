package com.termux.app.browser;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;

import androidx.browser.customtabs.CustomTabsIntent;

import com.termux.shared.interact.ShareUtils;
import com.termux.shared.logger.Logger;

public final class ChromeCustomTabLauncher {
    private static final String LOG_TAG = "ChromeCustomTabLauncher";
    private static final String CHROME_PACKAGE_NAME = "com.android.chrome";
    private static boolean customTabWasAttempted;

    private ChromeCustomTabLauncher() {
    }

    public static Intent buildFullScreenIntent(String url) {
        CustomTabsIntent customTabsIntent = new CustomTabsIntent.Builder().build();
        customTabsIntent.intent.setAction(Intent.ACTION_VIEW);
        customTabsIntent.intent.setData(Uri.parse(url));
        customTabsIntent.intent.setPackage(CHROME_PACKAGE_NAME);
        return customTabsIntent.intent;
    }

    public static void launch(Activity activity, String url) {
        try {
            Intent intent = buildFullScreenIntent(url);
            if (customTabWasAttempted
                && activity.getPackageManager().queryIntentActivities(intent, 0).isEmpty()) {
                throw new ActivityNotFoundException();
            }
            customTabWasAttempted = true;
            CustomTabsIntent customTabsIntent = new CustomTabsIntent.Builder().build();
            customTabsIntent.intent.setPackage(CHROME_PACKAGE_NAME);
            customTabsIntent.launchUrl(activity, Uri.parse(url));
        } catch (ActivityNotFoundException exception) {
            ShareUtils.openUrl(activity, url);
            Logger.logStackTraceWithMessage(LOG_TAG,
                "Chrome Custom Tab is unavailable", exception);
        }
    }
}
