package com.termux.app.browser;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.ParcelFileDescriptor;
import android.provider.Settings;
import android.os.SystemClock;
import android.view.MotionEvent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.browser.customtabs.CustomTabsIntent;
import android.app.UiAutomation;

import com.termux.app.TermuxActivity;
import com.termux.terminal.TerminalSession;
import com.termux.app.browser.TerminalSessionOverlay;

import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Field;

import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class TerminalUrlTapOverlayPermissionInstrumentedTest {

    @Test
    public void terminalUrlTapRequestsOverlayPermissionInsteadOfOpeningInAppBrowser() {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Instrumentation.ActivityMonitor monitor = instrumentation.addMonitor(
            new IntentFilterMatcher(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
            new Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null), true);
        ActivityScenario<TermuxActivity> scenario = ActivityScenario.launch(TermuxActivity.class);
        try {
            awaitTerminalReady(scenario, instrumentation);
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
            long monitorDeadline = SystemClock.uptimeMillis() + 5000;
            while (monitor.getHits() == 0 && SystemClock.uptimeMillis() < monitorDeadline) {
                SystemClock.sleep(100);
            }
            assertTrue("overlay permission settings must be started", monitor.getHits() > 0);
            instrumentation.waitForIdleSync();
            scenario.onActivity(activity -> {
                assertFalse(activity.getTermuxBrowserController().isBrowserVisible());
            });
        } finally {
            instrumentation.removeMonitor(monitor);
        }
    }

    @Test
    public void grantedOverlayPermissionOpensCustomTabAndTracksItsVisibility() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        UiAutomation automation = instrumentation.getUiAutomation();
        String packageName = instrumentation.getTargetContext().getPackageName();
        String previousMode = readOverlayAppOp(automation, packageName);
        ActivityScenario<TermuxActivity> scenario = null;
        Instrumentation.ActivityMonitor monitor = null;
        try {
            setOverlayAppOp(automation, packageName, "allow");
            scenario = ActivityScenario.launch(TermuxActivity.class);
            awaitTerminalReady(scenario, instrumentation);
            monitor = new CustomTabIntentMonitor();
            instrumentation.addMonitor(monitor);

            final CustomTabIntentMonitor activityMonitor = (CustomTabIntentMonitor) monitor;
            scenario.onActivity(activity -> {
                assertTrue(Settings.canDrawOverlays(activity));
                appendAndTapUrl(activity, "https://example.com/granted-overlay");
            });
            long deadline = SystemClock.uptimeMillis() + 5000;
            while (activityMonitor.getStartedIntent() == null && SystemClock.uptimeMillis() < deadline)
                SystemClock.sleep(100);
            Intent startedIntent = activityMonitor.getStartedIntent();
            if (startedIntent == null)
                throw new AssertionError("the granted URL tap must launch a Custom Tab; "
                    + describeTapOutcome(scenario));
            assertNotNull("the granted URL tap must launch a Custom Tab", startedIntent);
            assertEquals(Intent.ACTION_VIEW, startedIntent.getAction());
            assertEquals("https", startedIntent.getScheme());
            assertEquals("com.android.chrome", startedIntent.getPackage());
            assertTrue("the Custom Tab intent must carry its session",
                startedIntent.hasExtra(CustomTabsIntent.EXTRA_SESSION));

            ChromeCustomTabLauncher.TabVisibilityListener listener = launcherListener(scenario);
            scenario.onActivity(activity -> {
                listener.onTabShown();
                assertTrue(overlayIsShowing(activity));
                listener.onTabHidden();
                assertFalse(overlayIsShowing(activity));
            });
        } finally {
            if (monitor != null) instrumentation.removeMonitor(monitor);
            setOverlayAppOp(automation, packageName, previousMode);
        }
    }

    private static void awaitTerminalReady(ActivityScenario<TermuxActivity> scenario,
                                           Instrumentation instrumentation) {
        long deadline = SystemClock.uptimeMillis() + 120000;
        boolean[] ready = {false};
        while (!ready[0] && SystemClock.uptimeMillis() < deadline) {
            scenario.onActivity(activity -> ready[0] = activity.getTerminalView().getHeight() > 0
                && activity.getCurrentSession() != null
                && activity.getCurrentSession().getEmulator() != null);
            if (!ready[0]) {
                instrumentation.waitForIdleSync();
                SystemClock.sleep(100);
            }
        }
        assertTrue("the terminal view and current session must be ready before the tap", ready[0]);
        scenario.onActivity(activity -> {
            byte[] probe = "echo shell_ready_$((40+2))\r".getBytes(StandardCharsets.UTF_8);
            activity.getCurrentSession().write(probe, 0, probe.length);
        });
        boolean[] shellReady = {false};
        while (!shellReady[0] && SystemClock.uptimeMillis() < deadline) {
            scenario.onActivity(activity -> shellReady[0] = activity.getCurrentSession().getEmulator()
                .getScreen().getTranscriptText().contains("shell_ready_42"));
            if (!shellReady[0])
                SystemClock.sleep(100);
        }
        assertTrue("the shell must accept input before the tap", shellReady[0]);
    }

    private static void appendAndTapUrl(TermuxActivity activity, String url) {
        TerminalSession session = activity.getCurrentSession();
        assertNotNull(session);
        byte[] output = ("\u001b[2J\u001b[H" + url + "\r\n").getBytes(StandardCharsets.UTF_8);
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
    }

    private static ChromeCustomTabLauncher.TabVisibilityListener launcherListener(
            ActivityScenario<TermuxActivity> scenario) throws Exception {
        final Object[] launcherHolder = new Object[1];
        scenario.onActivity(activity -> {
            try {
                Field launcherField = TermuxActivity.class.getDeclaredField("mChromeCustomTabLauncher");
                launcherField.setAccessible(true);
                launcherHolder[0] = launcherField.get(activity);
            } catch (ReflectiveOperationException exception) {
                throw new AssertionError(exception);
            }
        });
        Field listenerField = ChromeCustomTabLauncher.class.getDeclaredField("listener");
        listenerField.setAccessible(true);
        return (ChromeCustomTabLauncher.TabVisibilityListener) listenerField.get(launcherHolder[0]);
    }

    private static final class CustomTabIntentMonitor extends Instrumentation.ActivityMonitor {

        private volatile Intent startedIntent;

        @Override
        public Instrumentation.ActivityResult onStartActivity(Intent intent) {
            if (Intent.ACTION_VIEW.equals(intent.getAction())
                    && "https".equals(intent.getScheme())) {
                startedIntent = intent;
                return new Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null);
            }
            return null;
        }

        Intent getStartedIntent() {
            return startedIntent;
        }
    }

    private static String describeTapOutcome(ActivityScenario<TermuxActivity> scenario) {
        StringBuilder outcome = new StringBuilder();
        scenario.onActivity(activity -> {
            try {
                Field launcherField = TermuxActivity.class.getDeclaredField("mChromeCustomTabLauncher");
                launcherField.setAccessible(true);
                Object launcher = launcherField.get(activity);
                for (String name : new String[] {"pendingUrl", "client", "serviceConnection"}) {
                    Field field = ChromeCustomTabLauncher.class.getDeclaredField(name);
                    field.setAccessible(true);
                    outcome.append(name).append('=').append(field.get(launcher)).append(", ");
                }
            } catch (ReflectiveOperationException exception) {
                throw new AssertionError(exception);
            }
            outcome.append("overlayShowing=").append(overlayIsShowing(activity))
                .append(", terminal=").append(activity.getTerminalView().getWidth())
                .append('x').append(activity.getTerminalView().getHeight())
                .append(", transcript=").append(activity.getCurrentSession().getEmulator()
                    .getScreen().getTranscriptText());
        });
        return outcome.toString();
    }

    private static boolean overlayIsShowing(TermuxActivity activity) {
        try {
            Field overlayField = TermuxActivity.class.getDeclaredField("mTerminalSessionOverlay");
            overlayField.setAccessible(true);
            return ((TerminalSessionOverlay) overlayField.get(activity)).isShowing();
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    private static String readOverlayAppOp(UiAutomation automation, String packageName)
            throws Exception {
        ParcelFileDescriptor descriptor = automation.executeShellCommand(
            "appops get " + packageName + " SYSTEM_ALERT_WINDOW");
        try (InputStream input = new ParcelFileDescriptor.AutoCloseInputStream(descriptor)) {
            ByteArrayOutputStream outputBytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[256];
            int read;
            while ((read = input.read(buffer)) != -1)
                outputBytes.write(buffer, 0, read);
            String output = new String(outputBytes.toByteArray(), StandardCharsets.UTF_8);
            int colon = output.indexOf(':');
            if (colon < 0) return "default";
            String mode = output.substring(colon + 1).trim().split("[;\\s]", 2)[0];
            return mode.isEmpty() ? "default" : mode;
        }
    }

    private static void setOverlayAppOp(UiAutomation automation, String packageName, String mode)
            throws Exception {
        ParcelFileDescriptor descriptor = automation.executeShellCommand(
            "appops set " + packageName + " SYSTEM_ALERT_WINDOW " + mode);
        try (InputStream input = new ParcelFileDescriptor.AutoCloseInputStream(descriptor)) {
            while (input.read() != -1) {
            }
        }
    }

    private static final class IntentFilterMatcher extends android.content.IntentFilter {
        IntentFilterMatcher(String action) {
            addAction(action);
            addDataScheme("package");
        }
    }
}
