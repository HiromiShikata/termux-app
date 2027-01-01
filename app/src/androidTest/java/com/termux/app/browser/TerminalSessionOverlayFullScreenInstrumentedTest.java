package com.termux.app.browser;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.UiAutomation;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.terminal.TerminalSession;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class TerminalSessionOverlayFullScreenInstrumentedTest {

    @Test
    public void overlayContainsToolbarAndRestoresActivityViewsAfterHide() throws Exception {
        UiAutomation automation = InstrumentationRegistry.getInstrumentation().getUiAutomation();
        String packageName = InstrumentationRegistry.getInstrumentation().getTargetContext()
            .getPackageName();
        automation.executeShellCommand("appops set " + packageName
            + " SYSTEM_ALERT_WINDOW allow").close();
        ActivityScenario<TermuxActivity> scenario = ActivityScenario.launch(TermuxActivity.class);
        try {
            waitForTerminal(scenario);
            ViewGroup[] originalParent = new ViewGroup[1];
            int[] originalIndex = new int[1];
            scenario.onActivity(activity -> {
                assertNotNull(activity.getCurrentSession());
                View root = activity.findViewById(R.id.activity_termux_root_view);
                originalParent[0] = (ViewGroup) root.getParent();
                originalIndex[0] = originalParent[0].indexOfChild(root);
                try {
                    Field stateField = TermuxActivity.class.getDeclaredField(
                        "mTerminalUrlOverlayState");
                    stateField.setAccessible(true);
                    TerminalUrlOverlayState state = (TerminalUrlOverlayState) stateField.get(activity);
                    state.onUrlTapped("https://overlay.example", true);
                    Method apply = TermuxActivity.class.getDeclaredMethod(
                        "applyTerminalUrlOverlayEffect", TerminalUrlOverlayEffect.class);
                    apply.setAccessible(true);
                    apply.invoke(activity, TerminalUrlOverlayEffect.showOverlay());
                } catch (ReflectiveOperationException exception) {
                    throw new AssertionError(exception);
                }
                int[] toolbarIds = {
                    R.id.terminal_toolbar_text_input, R.id.terminal_toolbar_enter_button,
                    R.id.terminal_toolbar_text_input_history_button,
                    R.id.terminal_toolbar_browser_toggle_button,
                    R.id.terminal_toolbar_keyboard_toggle_button,
                    R.id.terminal_toolbar_previous_session_button,
                    R.id.terminal_toolbar_next_session_button,
                    R.id.terminal_toolbar_session_sheet_button,
                    R.id.terminal_toolbar_jump_to_calling_session_button,
                    R.id.terminal_toolbar_voice_console_button
                };
                for (int id : toolbarIds) assertInOverlay(activity, id);
                assertInOverlay(activity, R.id.terminal_view);
                assertInOverlay(activity, R.id.session_info_bottom_container);
                assertInOverlay(activity, R.id.session_name_bar);
                EditText input = activity.findViewById(R.id.terminal_toolbar_text_input);
                input.setText("overlay-input");
                activity.findViewById(R.id.terminal_toolbar_enter_button).performClick();
                AlertDialog dialog = activity.showDialogOverTerminal(
                    new AlertDialog.Builder(activity).setMessage("overlay-dialog"));
                int expectedType = android.os.Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
                assertTrue(dialog.isShowing());
                assertTrue(dialog.getWindow().getAttributes().type == expectedType);
                dialog.dismiss();
            });
            waitForTranscript(scenario, "overlay-input");
            scenario.onActivity(activity -> {
                try {
                    Method apply = TermuxActivity.class.getDeclaredMethod(
                        "applyTerminalUrlOverlayEffect", TerminalUrlOverlayEffect.class);
                    apply.setAccessible(true);
                    apply.invoke(activity, TerminalUrlOverlayEffect.hideOverlay());
                } catch (ReflectiveOperationException exception) {
                    throw new AssertionError(exception);
                }
                assertNotNull(activity.findViewById(R.id.terminal_toolbar_text_input));
                assertNotNull(activity.findViewById(R.id.terminal_toolbar_voice_console_button));
                View root = activity.findViewById(R.id.activity_termux_root_view);
                assertTrue(root.getParent() == originalParent[0]);
                assertTrue(originalParent[0].indexOfChild(root) == originalIndex[0]);
                assertTrue(root.getRootView() == activity.getWindow().getDecorView());
            });
        } finally {
            scenario.onActivity(activity -> activity.setIntent(Intent.makeMainActivity(
                new ComponentName(activity, TermuxActivity.class))));
            scenario.close();
        }
    }

    private static void assertInOverlay(TermuxActivity activity, int id) {
        View view = activity.findViewById(id);
        assertNotNull(view);
        assertTrue(view.getRootView() != activity.getWindow().getDecorView());
    }

    private static void waitForTranscript(ActivityScenario<TermuxActivity> scenario, String text) {
        long deadline = SystemClock.uptimeMillis() + 30000;
        boolean[] found = {false};
        while (!found[0] && SystemClock.uptimeMillis() < deadline) {
            scenario.onActivity(activity -> found[0] = activity.getCurrentSession().getEmulator()
                .getScreen().getTranscriptText().contains(text));
            SystemClock.sleep(100);
        }
        assertTrue(found[0]);
    }

    private static void waitForTerminal(ActivityScenario<TermuxActivity> scenario) {
        long deadline = SystemClock.uptimeMillis() + 30000;
        boolean[] ready = {false};
        while (!ready[0] && SystemClock.uptimeMillis() < deadline) {
            scenario.onActivity(activity -> ready[0] = activity.getCurrentSession() != null
                && activity.getTerminalView().getHeight() > 0);
            SystemClock.sleep(100);
        }
        assertTrue(ready[0]);
    }
}
