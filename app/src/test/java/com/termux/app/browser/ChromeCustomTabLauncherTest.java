package com.termux.app.browser;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.ResolveInfo;
import android.os.IBinder;

import androidx.browser.customtabs.CustomTabsCallback;
import androidx.browser.customtabs.CustomTabsIntent;
import androidx.browser.customtabs.CustomTabsSession;

import java.util.concurrent.atomic.AtomicInteger;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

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
    public void buildsChromeIntentWithTheCustomTabsSessionExtra() {
        CustomTabsSession session = CustomTabsSession.createMockSessionForTesting(
            new ComponentName("com.android.chrome", "CustomTabs"));

        Intent intent = ChromeCustomTabLauncher.buildFullScreenIntent(
            "https://example.com/session", session);

        Assert.assertEquals("com.android.chrome", intent.getPackage());
        Assert.assertTrue(intent.hasExtra(CustomTabsIntent.EXTRA_SESSION));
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
    public void repeatedShownEventsDoNotProduceAHideEffect() {
        AtomicInteger hidden = new AtomicInteger();
        CustomTabsCallback callback = ChromeCustomTabLauncher.visibilityCallback(
            new ChromeCustomTabLauncher.TabVisibilityListener() {
                @Override
                public void onTabShown() { }

                @Override
                public void onTabHidden() {
                    hidden.incrementAndGet();
                }
            });

        callback.onNavigationEvent(CustomTabsCallback.TAB_SHOWN, null);
        callback.onNavigationEvent(CustomTabsCallback.TAB_SHOWN, null);

        Assert.assertEquals(0, hidden.get());
    }

    @Test
    public void hiddenEventWaitsUntilAllLauncherTabsAreHidden() {
        AtomicInteger hidden = new AtomicInteger();
        Set<Object> visibleTabs = new HashSet<>();
        ChromeCustomTabLauncher.TabVisibilityListener listener =
            new ChromeCustomTabLauncher.TabVisibilityListener() {
                @Override public void onTabShown() { }
                @Override public void onTabHidden() { hidden.incrementAndGet(); }
            };
        CustomTabsCallback first = ChromeCustomTabLauncher.visibilityCallback(listener, visibleTabs);
        CustomTabsCallback second = ChromeCustomTabLauncher.visibilityCallback(listener, visibleTabs);
        first.onNavigationEvent(CustomTabsCallback.TAB_SHOWN, null);
        second.onNavigationEvent(CustomTabsCallback.TAB_SHOWN, null);
        first.onNavigationEvent(CustomTabsCallback.TAB_HIDDEN, null);
        Assert.assertEquals(0, hidden.get());
        second.onNavigationEvent(CustomTabsCallback.TAB_HIDDEN, null);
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

    @Test
    public void queuesOnlyTheLatestUrlUntilTheSingleServiceBindingConnects() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Intent serviceIntent = new Intent("android.support.customtabs.action.CustomTabsService")
            .setPackage("com.android.chrome");
        Shadows.shadowOf(activity.getPackageManager()).setResolveInfosForIntent(serviceIntent,
            Collections.singletonList(new ResolveInfo()));
        RecordingContext context = new RecordingContext(activity);
        ChromeCustomTabLauncher launcher = new ChromeCustomTabLauncher(context,
            new NoOpVisibilityListener());

        launcher.open(activity, "https://example.com/first");
        launcher.open(activity, "https://example.com/latest");

        Assert.assertEquals(1, context.bindCount);
        Field pendingUrl = ChromeCustomTabLauncher.class.getDeclaredField("pendingUrl");
        pendingUrl.setAccessible(true);
        Assert.assertEquals("https://example.com/latest", pendingUrl.get(launcher));
    }

    @Test
    public void serviceDisconnectionDoesNotHideTheTab() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Intent serviceIntent = new Intent("android.support.customtabs.action.CustomTabsService")
            .setPackage("com.android.chrome");
        Shadows.shadowOf(activity.getPackageManager()).setResolveInfosForIntent(serviceIntent,
            Collections.singletonList(new ResolveInfo()));
        RecordingContext context = new RecordingContext(activity);
        AtomicInteger hidden = new AtomicInteger();
        ChromeCustomTabLauncher launcher = new ChromeCustomTabLauncher(context,
            new ChromeCustomTabLauncher.TabVisibilityListener() {
                @Override
                public void onTabShown() { }

                @Override
                public void onTabHidden() {
                    hidden.incrementAndGet();
                }
            });

        launcher.open(activity, "https://example.com/disconnect");
        context.connection.onServiceDisconnected(new ComponentName("com.android.chrome", "CustomTabs"));

        Assert.assertEquals(0, hidden.get());
    }

    @Test
    public void opensAfterServiceDisconnectionOrFallsBackWhenRebindingFails() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Intent serviceIntent = new Intent("android.support.customtabs.action.CustomTabsService")
            .setPackage("com.android.chrome");
        Shadows.shadowOf(activity.getPackageManager()).setResolveInfosForIntent(serviceIntent,
            Collections.singletonList(new ResolveInfo()));
        RecordingContext context = new RecordingContext(activity);
        ChromeCustomTabLauncher launcher = new ChromeCustomTabLauncher(context,
            new NoOpVisibilityListener());

        launcher.open(activity, "https://example.com/initial");
        context.connection.onServiceDisconnected(new ComponentName("com.android.chrome", "CustomTabs"));
        context.bindResult = false;
        launcher.open(activity, "https://example.com/after-disconnect");

        Intent fallbackIntent = Shadows.shadowOf(activity).getNextStartedActivity();
        Assert.assertNotNull(fallbackIntent);
        Assert.assertEquals(Intent.ACTION_VIEW, fallbackIntent.getAction());
        Assert.assertEquals("https://example.com/after-disconnect",
            fallbackIntent.getDataString());
        Assert.assertNull(fallbackIntent.getPackage());
    }

    @Test
    public void bindServiceThrowingFallsBackToShareUrlWithoutLaunchingCustomTab() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Intent serviceIntent = new Intent("android.support.customtabs.action.CustomTabsService")
            .setPackage("com.android.chrome");
        Shadows.shadowOf(activity.getPackageManager()).setResolveInfosForIntent(serviceIntent,
            Collections.singletonList(new ResolveInfo()));
        RecordingContext context = new RecordingContext(activity);
        context.bindFailure = new SecurityException("bind denied by policy");
        AtomicInteger callbacks = new AtomicInteger();
        ChromeCustomTabLauncher launcher = new ChromeCustomTabLauncher(context,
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

        launcher.open(activity, "https://example.com/bind-denied");

        Assert.assertEquals(1, context.bindCount);
        Intent fallbackIntent = Shadows.shadowOf(activity).getNextStartedActivity();
        Assert.assertNotNull(fallbackIntent);
        Assert.assertEquals(Intent.ACTION_VIEW, fallbackIntent.getAction());
        Assert.assertEquals("https://example.com/bind-denied", fallbackIntent.getDataString());
        Assert.assertNull(fallbackIntent.getPackage());
        Assert.assertNull(Shadows.shadowOf(activity).getNextStartedActivity());
        Assert.assertEquals(0, callbacks.get());
    }

    @Test
    public void secondOpenAfterNullBindingIsNotSwallowed() {
        launchSecondOpenAfterDeadBinding(new DeadBindingSignal() {
            @Override
            public void deliver(ServiceConnection connection, ComponentName name) {
                connection.onNullBinding(name);
            }
        });
    }

    @Test
    public void secondOpenAfterBindingDiedIsNotSwallowed() {
        launchSecondOpenAfterDeadBinding(new DeadBindingSignal() {
            @Override
            public void deliver(ServiceConnection connection, ComponentName name) {
                connection.onBindingDied(name);
            }
        });
    }

    @Test
    public void nullBindingFallsBackToOpeningTheTappedUrl() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Intent serviceIntent = new Intent("android.support.customtabs.action.CustomTabsService")
            .setPackage("com.android.chrome");
        Shadows.shadowOf(activity.getPackageManager()).setResolveInfosForIntent(serviceIntent,
            Collections.singletonList(new ResolveInfo()));
        RecordingContext context = new RecordingContext(activity);
        ChromeCustomTabLauncher launcher = new ChromeCustomTabLauncher(context,
            new NoOpVisibilityListener());
        ComponentName chromeName = new ComponentName("com.android.chrome", "CustomTabs");

        launcher.open(activity, "https://example.com/null-binding");
        context.connection.onNullBinding(chromeName);

        Assert.assertEquals(1, context.bindCount);
        Intent fallbackIntent = Shadows.shadowOf(activity).getNextStartedActivity();
        Assert.assertNotNull("tapped URL was dropped after onNullBinding", fallbackIntent);
        Assert.assertEquals(Intent.ACTION_VIEW, fallbackIntent.getAction());
        Assert.assertEquals("https://example.com/null-binding", fallbackIntent.getDataString());
        Assert.assertNull(fallbackIntent.getPackage());
        Assert.assertNull(Shadows.shadowOf(activity).getNextStartedActivity());
    }

    @Test
    public void bindingDiedFallsBackToOpeningTheTappedUrl() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Intent serviceIntent = new Intent("android.support.customtabs.action.CustomTabsService")
            .setPackage("com.android.chrome");
        Shadows.shadowOf(activity.getPackageManager()).setResolveInfosForIntent(serviceIntent,
            Collections.singletonList(new ResolveInfo()));
        RecordingContext context = new RecordingContext(activity);
        ChromeCustomTabLauncher launcher = new ChromeCustomTabLauncher(context,
            new NoOpVisibilityListener());
        ComponentName chromeName = new ComponentName("com.android.chrome", "CustomTabs");

        launcher.open(activity, "https://example.com/binding-died");
        context.connection.onBindingDied(chromeName);

        Assert.assertEquals(1, context.bindCount);
        Intent fallbackIntent = Shadows.shadowOf(activity).getNextStartedActivity();
        Assert.assertNotNull("tapped URL was dropped after onBindingDied", fallbackIntent);
        Assert.assertEquals(Intent.ACTION_VIEW, fallbackIntent.getAction());
        Assert.assertEquals("https://example.com/binding-died", fallbackIntent.getDataString());
        Assert.assertNull(fallbackIntent.getPackage());
        Assert.assertNull(Shadows.shadowOf(activity).getNextStartedActivity());
    }

    private void launchSecondOpenAfterDeadBinding(DeadBindingSignal signal) {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Intent serviceIntent = new Intent("android.support.customtabs.action.CustomTabsService")
            .setPackage("com.android.chrome");
        Shadows.shadowOf(activity.getPackageManager()).setResolveInfosForIntent(serviceIntent,
            Collections.singletonList(new ResolveInfo()));
        RecordingContext context = new RecordingContext(activity);
        ChromeCustomTabLauncher launcher = new ChromeCustomTabLauncher(context,
            new NoOpVisibilityListener());
        ComponentName chromeName = new ComponentName("com.android.chrome", "CustomTabs");

        launcher.open(activity, "https://example.com/never-connected");
        signal.deliver(context.connection, chromeName);
        launcher.open(activity, "https://example.com/second-tap");

        boolean rebound = context.bindCount == 2;
        Intent fallbackIntent = Shadows.shadowOf(activity).getNextStartedActivity();
        Assert.assertTrue("second open must bind again or fall back, but bindCount="
            + context.bindCount + " and no fallback was started",
            rebound || fallbackIntent != null);
    }

    private interface DeadBindingSignal {
        void deliver(ServiceConnection connection, ComponentName name);
    }

    private static final class NoOpVisibilityListener implements ChromeCustomTabLauncher.TabVisibilityListener {
        @Override
        public void onTabShown() { }

        @Override
        public void onTabHidden() { }
    }

    private static final class RecordingContext extends ContextWrapper {
        int bindCount;
        ServiceConnection connection;
        boolean bindResult = true;
        RuntimeException bindFailure;

        RecordingContext(Context base) {
            super(base);
        }

        @Override
        public boolean bindService(Intent intent, ServiceConnection serviceConnection, int flags) {
            bindCount++;
            connection = serviceConnection;
            if (bindFailure != null) throw bindFailure;
            return bindResult;
        }

        @Override
        public void unbindService(ServiceConnection serviceConnection) {
        }
    }
}
