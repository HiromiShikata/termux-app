package com.termux.app.browser;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import java.util.HashSet;
import java.util.Set;
import android.os.Handler;
import android.os.Looper;

import androidx.browser.customtabs.CustomTabsCallback;
import androidx.browser.customtabs.CustomTabsClient;
import androidx.browser.customtabs.CustomTabsIntent;
import androidx.browser.customtabs.CustomTabsServiceConnection;
import androidx.browser.customtabs.CustomTabsSession;

import com.termux.shared.interact.ShareUtils;
import com.termux.shared.logger.Logger;

public final class ChromeCustomTabLauncher {
    private static final String LOG_TAG = "ChromeCustomTabLauncher";
    private static final String CHROME_PACKAGE_NAME = "com.android.chrome";

    public interface TabVisibilityListener {
        void onTabShown();
        void onTabHidden();
    }

    private final Context context;
    private final TabVisibilityListener listener;
    private CustomTabsServiceConnection serviceConnection;
    private CustomTabsClient client;
    private Activity pendingActivity;
    private String pendingUrl;
    private final Set<Object> visibleTabs = new HashSet<>();

    public ChromeCustomTabLauncher(Context context, TabVisibilityListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void open(Activity activity, String url) {
        pendingActivity = activity;
        pendingUrl = url;
        Intent serviceIntent = new Intent("android.support.customtabs.action.CustomTabsService")
            .setPackage(CHROME_PACKAGE_NAME);
        if (context.getPackageManager().queryIntentServices(serviceIntent, 0).isEmpty()) {
            clearPendingUrl();
            ShareUtils.openUrl(activity, url);
            return;
        }
        if (client != null) {
            launchPendingUrl();
            return;
        }
        if (serviceConnection != null) return;
        serviceConnection = new CustomTabsServiceConnection() {
            @Override
            public void onCustomTabsServiceConnected(ComponentName name, CustomTabsClient connectedClient) {
                client = connectedClient;
                launchPendingUrl();
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
                client = null;
                CustomTabsServiceConnection disconnectedConnection = serviceConnection;
                serviceConnection = null;
                if (disconnectedConnection != null)
                    context.unbindService(disconnectedConnection);
            }

            @Override
            public void onNullBinding(ComponentName name) {
                discardBinding(this);
            }

            @Override
            public void onBindingDied(ComponentName name) {
                discardBinding(this);
            }
        };
        boolean bound;
        try {
            bound = CustomTabsClient.bindCustomTabsService(
                context, CHROME_PACKAGE_NAME, serviceConnection);
        } catch (RuntimeException exception) {
            Logger.logStackTraceWithMessage(LOG_TAG,
                "Failed to bind Chrome custom tabs service", exception);
            bound = false;
        }
        if (!bound) {
            clearPendingUrl();
            serviceConnection = null;
            ShareUtils.openUrl(activity, url);
        }
    }

    public void dispose() {
        if (serviceConnection != null) {
            context.unbindService(serviceConnection);
            serviceConnection = null;
        }
        clearPendingUrl();
        client = null;
    }

    public static CustomTabsCallback visibilityCallback(TabVisibilityListener listener) {
        return visibilityCallback(listener, new HashSet<>());
    }

    public static CustomTabsCallback visibilityCallback(TabVisibilityListener listener, Set<Object> visibleTabs) {
        Handler mainHandler = new Handler(Looper.getMainLooper());
        return new CustomTabsCallback() {
            @Override
            public void onNavigationEvent(int navigationEvent, android.os.Bundle extras) {
                if (navigationEvent == CustomTabsCallback.TAB_SHOWN) {
                    visibleTabs.add(extras == null ? new Object() : extras);
                    notifyOnMainLooper(mainHandler, listener::onTabShown);
                } else if (navigationEvent == CustomTabsCallback.TAB_HIDDEN) {
                    if (extras != null) visibleTabs.remove(extras);
                    if (visibleTabs.isEmpty()) notifyOnMainLooper(mainHandler, listener::onTabHidden);
                }
            }
        };
    }

    public static Intent buildFullScreenIntent(String url, CustomTabsSession session) {
        CustomTabsIntent customTabsIntent = new CustomTabsIntent.Builder(session).build();
        customTabsIntent.intent.setAction(Intent.ACTION_VIEW);
        customTabsIntent.intent.setData(Uri.parse(url));
        customTabsIntent.intent.setPackage(CHROME_PACKAGE_NAME);
        return customTabsIntent.intent;
    }

    private void launchPendingUrl() {
        if (pendingActivity == null || pendingUrl == null || client == null) return;
        Activity activity = pendingActivity;
        String url = pendingUrl;
        pendingActivity = null;
        pendingUrl = null;
        CustomTabsSession session = client.newSession(visibilityCallback(listener, visibleTabs));
        activity.startActivity(buildFullScreenIntent(url, session));
    }

    private void discardBinding(CustomTabsServiceConnection connection) {
        if (serviceConnection != connection) return;
        Activity activity = pendingActivity;
        String url = pendingUrl;
        client = null;
        serviceConnection = null;
        context.unbindService(connection);
        if (activity != null && url != null) ShareUtils.openUrl(activity, url);
        clearPendingUrl();
    }

    private void clearPendingUrl() {
        pendingActivity = null;
        pendingUrl = null;
    }

    private static void notifyOnMainLooper(Handler mainHandler, Runnable callback) {
        if (Looper.myLooper() == Looper.getMainLooper()) callback.run();
        else mainHandler.post(callback);
    }
}
