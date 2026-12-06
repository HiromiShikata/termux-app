package com.termux.app.link;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.util.DisplayMetrics;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.browser.customtabs.CustomTabsClient;
import androidx.browser.customtabs.CustomTabsIntent;
import androidx.browser.customtabs.CustomTabsService;

import com.termux.shared.logger.Logger;

public final class ChromeCustomTabUrlOpener implements UrlOpener {

    private static final String LOG_TAG = "ChromeCustomTabUrlOpener";

    public static final String CHROME_PACKAGE_NAME = "com.android.chrome";

    public static final int REQUEST_CODE_OPEN_URL = 4103;

    public static final float PORTRAIT_SHEET_HEIGHT_RATIO = 0.6f;

    public static final float LANDSCAPE_SIDE_SHEET_WIDTH_RATIO = 0.5f;

    public static final int SIDE_SHEET_BREAKPOINT_DP = 400;

    private final Activity mActivity;

    public ChromeCustomTabUrlOpener(@NonNull Activity activity) {
        this.mActivity = activity;
    }

    @Nullable
    public static String selectPackageName(boolean chromeSupportsCustomTabs,
                                           @Nullable String defaultCustomTabsProviderPackageName) {
        if (chromeSupportsCustomTabs) return CHROME_PACKAGE_NAME;
        return defaultCustomTabsProviderPackageName;
    }

    @NonNull
    public static Intent buildIntent(@NonNull Uri url, @Nullable String packageName, boolean landscape,
                                     int windowWidthPx, int windowHeightPx) {
        if (packageName == null) return new Intent(Intent.ACTION_VIEW, url);

        CustomTabsIntent.Builder builder = new CustomTabsIntent.Builder()
            .setBackgroundInteractionEnabled(true);
        if (landscape) {
            builder.setInitialActivityWidthPx((int) (windowWidthPx * LANDSCAPE_SIDE_SHEET_WIDTH_RATIO))
                .setActivitySideSheetBreakpointDp(SIDE_SHEET_BREAKPOINT_DP);
        } else {
            builder.setInitialActivityHeightPx((int) (windowHeightPx * PORTRAIT_SHEET_HEIGHT_RATIO),
                CustomTabsIntent.ACTIVITY_HEIGHT_ADJUSTABLE);
        }
        Intent intent = builder.build().intent;
        intent.setData(url);
        intent.setPackage(packageName);
        return intent;
    }

    @Override
    public void openUrl(@NonNull String url) {
        DisplayMetrics displayMetrics = mActivity.getResources().getDisplayMetrics();
        boolean landscape = mActivity.getResources().getConfiguration().orientation
            == Configuration.ORIENTATION_LANDSCAPE;
        Intent intent = buildIntent(Uri.parse(url), resolvePackageName(mActivity), landscape,
            displayMetrics.widthPixels, displayMetrics.heightPixels);
        try {
            mActivity.startActivityForResult(intent, REQUEST_CODE_OPEN_URL);
        } catch (ActivityNotFoundException activityNotFound) {
            Logger.logError(LOG_TAG, "No activity can open the URL: " + activityNotFound.getMessage());
        }
    }

    @Nullable
    private static String resolvePackageName(@NonNull Context context) {
        Intent customTabsServiceIntent = new Intent(CustomTabsService.ACTION_CUSTOM_TABS_CONNECTION)
            .setPackage(CHROME_PACKAGE_NAME);
        boolean chromeSupportsCustomTabs =
            context.getPackageManager().resolveService(customTabsServiceIntent, 0) != null;
        return selectPackageName(chromeSupportsCustomTabs, CustomTabsClient.getPackageName(context, null));
    }
}
