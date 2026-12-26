package com.termux.app.browser;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.provider.Settings;

import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.termux.app.TermuxActivity;

import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class TerminalUrlTapOverlayPermissionInstrumentedTest {

    @Test
    public void terminalUrlTapRequestsOverlayPermissionInsteadOfOpeningInAppBrowser() {
        ActivityScenario<TermuxActivity> scenario = ActivityScenario.launch(TermuxActivity.class);
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Instrumentation.ActivityMonitor monitor = instrumentation.addMonitor(
            new IntentFilterMatcher(Settings.ACTION_MANAGE_OVERLAY_PERMISSION), null, false);
        try {
            scenario.onActivity(activity -> {
                Assume.assumeFalse(Settings.canDrawOverlays(activity));
                activity.openTappedUrlWithSessionOverlay("https://example.com/terminal-tap");
                assertFalse(activity.getTermuxBrowserController().isBrowserVisible());
            });

            Activity settingsActivity = instrumentation.waitForMonitorWithTimeout(monitor, 5000);
            assertNotNull(settingsActivity);
            settingsActivity.finish();
        } finally {
            instrumentation.removeMonitor(monitor);
            scenario.close();
        }
    }

    private static final class IntentFilterMatcher extends android.content.IntentFilter {
        IntentFilterMatcher(String action) {
            addAction(action);
        }
    }
}
