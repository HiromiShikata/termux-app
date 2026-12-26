package com.termux.app.browser;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.provider.Settings;
import android.os.SystemClock;
import android.view.MotionEvent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.termux.app.TermuxActivity;
import com.termux.terminal.TerminalSession;

import java.nio.charset.StandardCharsets;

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
                TerminalSession session = activity.getCurrentSession();
                assertNotNull(session);
                String url = "https://example.com/terminal-tap";
                byte[] output = ("\u001b[2J\u001b[H" + url + "\r\n").getBytes(
                    StandardCharsets.UTF_8);
                assertNotNull(session.getEmulator());
                session.getEmulator().append(output, output.length);
                activity.getTerminalView().onScreenUpdated();

                long eventTime = System.currentTimeMillis();
                float x = 60f;
                float y = 0f;
                for (int candidateY = 0; candidateY < activity.getTerminalView().getHeight(); candidateY++) {
                    MotionEvent probe = MotionEvent.obtain(eventTime, eventTime,
                        MotionEvent.ACTION_MOVE, x, candidateY, 0);
                    int row = activity.getTerminalView().getColumnAndRow(probe, true)[1];
                    probe.recycle();
                    if (row == 0) {
                        y = candidateY;
                        break;
                    }
                }
                MotionEvent down = MotionEvent.obtain(eventTime, eventTime,
                    MotionEvent.ACTION_DOWN, x, y, 0);
                MotionEvent up = MotionEvent.obtain(eventTime, eventTime + 50,
                    MotionEvent.ACTION_UP, x, y, 0);
                activity.getTerminalView().dispatchTouchEvent(down);
                activity.getTerminalView().dispatchTouchEvent(up);
                down.recycle();
                up.recycle();
                assertFalse("terminal URL tap must not open the in-app browser",
                    activity.getTermuxBrowserController().isBrowserVisible());
            });

            instrumentation.waitForIdleSync();
            SystemClock.sleep(500);
            scenario.onActivity(activity -> {
                assertFalse("terminal URL tap must not open the in-app browser",
                    activity.getTermuxBrowserController().isBrowserVisible());
            });
            Activity settingsActivity = instrumentation.waitForMonitorWithTimeout(monitor, 5000);
            assertNotNull(settingsActivity);
            settingsActivity.finish();
            instrumentation.waitForIdleSync();
            scenario.onActivity(activity -> {
                assertFalse(activity.getTermuxBrowserController().isBrowserVisible());
            });
        } finally {
            instrumentation.removeMonitor(monitor);
        }
    }

    private static final class IntentFilterMatcher extends android.content.IntentFilter {
        IntentFilterMatcher(String action) {
            addAction(action);
        }
    }
}
