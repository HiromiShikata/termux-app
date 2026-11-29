package com.termux.app.browser;

import android.app.Activity;
import android.content.Intent;

import com.termux.app.activities.SessionDefinitionConfigActivity;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.diagnostics.DiagnosticEvent;
import com.termux.app.diagnostics.DiagnosticEventLogHolder;
import com.termux.app.diagnostics.DiagnosticEventType;
import com.termux.app.settingslink.SettingsLinkTarget;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

@RunWith(RobolectricTestRunner.class)
public class BrowserSettingsLinkHostTest {

    @Test
    public void openTargetSessionDefinitionConfigStartsActivityWithUrl() {
        Activity activity = Robolectric.buildActivity(Activity.class).create().get();
        BrowserSettingsLinkHost host = new BrowserSettingsLinkHost(activity, new Runnable() {
            @Override
            public void run() {
            }
        }, new BrowserSettingsLinkHost.Toaster() {
            @Override
            public void showShortToast(String text) {
            }
        });
        String url = "https://example.test/session.json";

        host.openTarget(SettingsLinkTarget.SESSION_DEFINITION_CONFIG,
            Collections.singletonMap("url", url));

        Intent started = Shadows.shadowOf(activity).getNextStartedActivity();
        Assert.assertEquals(SessionDefinitionConfigActivity.class.getName(),
            started.getComponent().getClassName());
        Assert.assertEquals(url,
            started.getStringExtra(SessionDefinitionConfigActivity.EXTRA_SESSION_DEFINITION_URL));
    }

    @Test
    public void openTargetSettingsStartsSettingsActivity() {
        Activity activity = Robolectric.buildActivity(Activity.class).create().get();
        BrowserSettingsLinkHost host = new BrowserSettingsLinkHost(activity, new Runnable() {
            @Override
            public void run() {
            }
        }, new BrowserSettingsLinkHost.Toaster() {
            @Override
            public void showShortToast(String text) {
            }
        });

        host.openTarget(SettingsLinkTarget.SETTINGS, Collections.<String, String>emptyMap());

        Intent started = Shadows.shadowOf(activity).getNextStartedActivity();
        Assert.assertEquals(SettingsActivity.class.getName(), started.getComponent().getClassName());
        Assert.assertTrue(started.getExtras() == null || started.getExtras().isEmpty());
    }

    @Test
    public void everySettingsLinkTargetHasAHandler() {
        for (SettingsLinkTarget target : SettingsLinkTarget.values()) {
            Assert.assertTrue(target.toString(), BrowserSettingsLinkHost.isHandled(target));
        }
    }

    @Test
    public void openTargetStartsExactlyOneActivityForEveryTargetWithoutMalformedReport() {
        for (SettingsLinkTarget target : SettingsLinkTarget.values()) {
            Activity activity = Robolectric.buildActivity(Activity.class).create().get();
            final AtomicInteger malformedReports = new AtomicInteger();
            BrowserSettingsLinkHost host = new BrowserSettingsLinkHost(activity, new Runnable() {
                @Override
                public void run() {
                }
            }, new BrowserSettingsLinkHost.Toaster() {
                @Override
                public void showShortToast(String text) {
                    malformedReports.incrementAndGet();
                }
            });
            Map<String, String> parameters = target == SettingsLinkTarget.SESSION_DEFINITION_CONFIG
                ? Collections.singletonMap("url", "https://example.test/session.json")
                : Collections.<String, String>emptyMap();

            host.openTarget(target, parameters);

            Assert.assertNotNull(target.toString(), Shadows.shadowOf(activity).getNextStartedActivity());
            Assert.assertNull(target.toString(), Shadows.shadowOf(activity).getNextStartedActivity());
            Assert.assertEquals(target.toString(), 0, malformedReports.get());
        }
    }

    @Test
    public void startAppUpdateRunsOnceWithoutStartingActivity() {
        Activity activity = Robolectric.buildActivity(Activity.class).create().get();
        final AtomicInteger calls = new AtomicInteger();
        BrowserSettingsLinkHost host = new BrowserSettingsLinkHost(activity, new Runnable() {
            @Override
            public void run() {
                calls.incrementAndGet();
            }
        }, new BrowserSettingsLinkHost.Toaster() {
            @Override
            public void showShortToast(String text) {
            }
        });

        host.startAppUpdate();

        Assert.assertEquals(1, calls.get());
        Assert.assertNull(Shadows.shadowOf(activity).getNextStartedActivity());
    }

    @Test
    public void reportMalformedLinkRecordsReasonAndShowsToastWithoutUrl() {
        Activity activity = Robolectric.buildActivity(Activity.class).create().get();
        final String url = "https://github.com/HiromiShikata/termux-app/releases/latest"
            + "#hs-termux-open=settings&token=SECRETVALUE123";
        final String reason = "settings link has an unsupported parameter";
        final AtomicInteger toastCalls = new AtomicInteger();
        final String[] toastText = new String[1];
        BrowserSettingsLinkHost host = new BrowserSettingsLinkHost(activity, new Runnable() {
            @Override
            public void run() {
            }
        }, new BrowserSettingsLinkHost.Toaster() {
            @Override
            public void showShortToast(String text) {
                toastCalls.incrementAndGet();
                toastText[0] = text;
            }
        });

        host.reportMalformedLink(url, reason);

        DiagnosticEvent event = DiagnosticEventLogHolder.getInstance().tail(1).get(0);
        Assert.assertEquals(DiagnosticEventType.MALFORMED_SETTINGS_LINK, event.getType());
        Assert.assertEquals(reason, event.getDetail());
        Assert.assertEquals(1, toastCalls.get());
        Assert.assertEquals(reason, toastText[0]);
        Assert.assertFalse(event.getDetail().contains(url));
        Assert.assertFalse(toastText[0].contains(url));
        Assert.assertFalse(event.getDetail().contains("SECRETVALUE123"));
        Assert.assertFalse(toastText[0].contains("SECRETVALUE123"));
        Assert.assertNull(Shadows.shadowOf(activity).getNextStartedActivity());
    }
}
