package com.termux.app.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.ActivityManager;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Environment;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityWindowInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.BySelector;
import androidx.test.uiautomator.Configurator;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;
import androidx.test.rule.GrantPermissionRule;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.ownercall.CallingSessionRemove;
import com.termux.app.ownercall.LocalOwnerCallServer;
import com.termux.app.voiceconsole.VoiceConsoleRuntime;
import com.termux.terminal.TerminalSession;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class TerminalUrlChromeCustomTabDeviceInstrumentedTest {

    private static final String LOG_TAG = "ChromeOverlayDeviceTest";
    private static final String CHROME = "com.android.chrome";
    private static final String COMMAND_LINE_FILE = "/data/local/tmp/chrome-command-line";
    private static final String SECOND_SESSION_NAME = "https://github.com/example/example/issues/1";
    private static final long WAIT_MILLIS = 20000;

    private static final int[] PART_IDS = {
        R.id.session_name_bar, R.id.terminal_view, R.id.session_info_bottom_container,
        R.id.terminal_toolbar_voice_console_button, R.id.terminal_toolbar_view_pager,
        R.id.terminal_toolbar_text_input_history_button, R.id.terminal_toolbar_text_input,
        R.id.terminal_toolbar_enter_button, R.id.terminal_toolbar_browser_toggle_button,
        R.id.terminal_toolbar_keyboard_toggle_button,
        R.id.terminal_toolbar_previous_session_button, R.id.terminal_toolbar_next_session_button,
        R.id.terminal_toolbar_jump_to_calling_session_button,
        R.id.terminal_toolbar_session_sheet_button
    };

    private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    private final List<String> failures = new ArrayList<>();
    private final StringBuilder report = new StringBuilder();
    private UiAutomation automation;
    private UiDevice device;
    private Context context;
    private String packageName;
    private String testPackageName;
    private String previousOverlayMode;
    private String previousImeSetting;
    private String previousInputMethod;
    private PageServer server;
    private ActivityScenario<TermuxActivity> scenario;
    private LocalOwnerCallServer ownerCallServer;

    @org.junit.Rule
    public GrantPermissionRule writeExternalStoragePermissionRule =
        GrantPermissionRule.grant(Manifest.permission.WRITE_EXTERNAL_STORAGE);

    private interface Condition {
        boolean holds() throws Exception;
    }

    private interface Check {
        void run() throws Exception;
    }

    private interface ActivityFunction<T> {
        T apply(TermuxActivity activity) throws Exception;
    }

    @Before
    public void setUp() throws Exception {
        automation = instrumentation.getUiAutomation();
        AccessibilityServiceInfo info = automation.getServiceInfo();
        info.flags |= AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
        automation.setServiceInfo(info);
        device = UiDevice.getInstance(instrumentation);
        Configurator.getInstance().setWaitForIdleTimeout(500);
        context = instrumentation.getTargetContext();
        packageName = context.getPackageName();
        testPackageName = instrumentation.getContext().getPackageName();
        previousOverlayMode = overlayMode();
        previousImeSetting = shell("settings get secure show_ime_with_hard_keyboard").trim();
        shell("settings put secure show_ime_with_hard_keyboard 1");
        previousInputMethod = shell("settings get secure default_input_method").trim();
        server = new PageServer();
        if (Build.VERSION.SDK_INT >= 33)
            shell("pm grant " + packageName + " android.permission.POST_NOTIFICATIONS");
    }

    @After
    public void tearDown() throws Exception {
        try {
            if (scenario != null) {
                bringTermuxToFront();
                scenario.onActivity(activity -> activity.setIntent(Intent.makeMainActivity(
                    new ComponentName(activity, TermuxActivity.class))));
                scenario.close();
            }
        } finally {
            server.close();
            shell("am force-stop " + CHROME);
            shell("am clear-debug-app");
            shell("rm -f " + COMMAND_LINE_FILE);
            shell("appops set " + packageName + " SYSTEM_ALERT_WINDOW " + previousOverlayMode);
            if (previousImeSetting.equals("null"))
                shell("settings delete secure show_ime_with_hard_keyboard");
            else
                shell("settings put secure show_ime_with_hard_keyboard " + previousImeSetting);
            if (!previousInputMethod.equals("null"))
                shell("ime set " + previousInputMethod);
            shell("ime disable " + testPackageName + "/com.termux.app.browser.FloatingTestInputMethod");
        }
    }

    @Test
    public void tappedTerminalUrlOpensChromeCustomTabAboveTheWorkingTerminalScreen() throws Exception {
        shell("appops set " + packageName + " SYSTEM_ALERT_WINDOW allow");
        prepareChrome();
        logInWithChrome();
        launchTermux();

        Map<Integer, int[]> browserParts = new LinkedHashMap<>();
        int[] baselineTerminalTop = new int[1];
        check("a-baseline", () -> {
            String url = server.url("/page?step=a");
            onActivity(activity -> {
                activity.getTermuxBrowserController().openUrlInNewTab(url);
                activity.getTermuxBrowserController().showBrowser();
                return null;
            });
            await("in-app browser request", () -> server.request("step=a") != null);
            await("in-app browser visible",
                () -> onActivity(a -> a.getTermuxBrowserController().isBrowserVisible()));
            SystemClock.sleep(2000);
            screenshot("cct-a-in-app-browser");
            browserParts.putAll(partBounds());
            baselineTerminalTop[0] = browserParts.get(R.id.terminal_view)[1];
            note("baseline terminal top=" + baselineTerminalTop[0] + " parts=" + describe(browserParts));
            assertTrue("in-app browser must not be logged in", !server.request("step=a").loggedIn);
            assertTrue("page text 'not logged in' must be on screen", seeText("not logged in"));
        });
        onActivity(activity -> {
            activity.getTermuxBrowserController().showTerminal();
            return null;
        });
        SystemClock.sleep(1000);
        Map<Integer, int[]> terminalParts = partBounds();
        String terminalPartsSession = onActivity(a -> a.getCurrentSession().mHandle);

        check("b-tap-url", () -> {
            tapTerminalUrl(server.url("/page?step=b"));
            assertCustomTabShowsLoggedInPage("step=b");
            screenshot("cct-b-tap-url");
            assertOverlayMatchesBaseline(browserParts, baselineTerminalTop[0]);
        });
        check("b-tap-url-with-keyboard", () -> {
            closeCustomTabs();
            long[] nextTap = new long[1];
            await("keyboard open before the tap", () -> {
                if (keyboardShown())
                    return true;
                if (SystemClock.uptimeMillis() >= nextTap[0]) {
                    tap(R.id.terminal_view, 0.5f, 0.7f);
                    nextTap[0] = SystemClock.uptimeMillis() + 3000;
                }
                return keyboardShown();
            });
            SystemClock.sleep(1000);
            screenshot("cct-b-keyboard-before-tap");
            tapTerminalUrl(server.url("/page?step=k"));
            assertCustomTabShowsLoggedInPage("step=k");
            await("keyboard closed under the Custom Tab", () -> !keyboardShown());
            SystemClock.sleep(1500);
            screenshot("cct-b-tap-url-with-keyboard");
            assertOverlayMatchesBaseline(browserParts, baselineTerminalTop[0]);
        });

        check("c-text-field", () -> {
            ensureOverlay("/page?step=c");
            tap(R.id.terminal_toolbar_text_input, 0.5f, 0.5f);
            await("keyboard open", this::keyboardShown);
            SystemClock.sleep(1500);
            shell("input text echo_from_field");
            await("typed text in the field", () -> onActivity(a ->
                ((EditText) a.findViewById(R.id.terminal_toolbar_text_input)).getText()
                    .toString().contains("echo_from_field")));
            screenshot("cct-c-text-field");
            int[] field = bounds(R.id.terminal_toolbar_text_input);
            int[] overlay = overlayBounds();
            int imeTop = keyboardTop();
            note("field=" + rect(field) + " overlay=" + rect(overlay) + " imeTop=" + imeTop
                + " screen=" + device.getDisplayHeight());
            assertTrue("field must be above the keyboard", field[1] + field[3] <= imeTop);
            assertTrue("part of the page must stay visible", overlay[1] >= device.getDisplayHeight() / 6);
            assertOverlayRemainsWhileCustomTabIsAbove("after text reached the overlay field");
            tap(R.id.terminal_toolbar_enter_button, 0.5f, 0.5f);
            await("sent text in the session", () -> transcript().contains("echo_from_field"));
            closeKeyboard();
            await("keyboard closed after sending field text", () -> !keyboardShown());
            assertOverlayRemainsWhileCustomTabIsAbove("after the field keyboard closed");
        });

        check("c-floating-keyboard", () -> {
            String testIme = testPackageName + "/com.termux.app.browser.FloatingTestInputMethod";
            String savedIme = shell("settings get secure default_input_method").trim();
            try {
                shell("ime enable " + testIme);
                shell("ime set " + testIme);
                assertTrue("the floating test keyboard must be selected",
                    shell("settings get secure default_input_method").trim().contains("FloatingTestInputMethod"));
                ensureOverlay("/page?step=cf");
                closeKeyboard();
                int[] expectedOverlay = overlayBounds();
                UiObject2 closeButton = device.findObject(By.res(CHROME, "close_button"));
                assertNotNull("Custom Tab close button", closeButton);
                Rect expectedClose = closeButton.getVisibleBounds();
                int[] expectedField = bounds(R.id.terminal_toolbar_text_input);
                tap(R.id.terminal_toolbar_text_input, 0.5f, 0.5f);
                await("floating keyboard open", this::keyboardShown);
                SystemClock.sleep(1500);
                screenshot("cct-c-floating-keyboard");
                int[] actualOverlay = overlayBounds();
                String overlayMove = "expected=" + rect(expectedOverlay) + " actual=" + rect(actualOverlay)
                    + " paddingBottom=" + onActivity(a -> overlayRoot(a).getPaddingBottom())
                    + " keyboardTop=" + keyboardTop() + " screen=" + device.getDisplayHeight();
                note("floating " + overlayMove);
                assertTrue("overlay bounds must not move " + overlayMove,
                    java.util.Arrays.equals(expectedOverlay, actualOverlay));
                assertTrue("input field bounds must not move", java.util.Arrays.equals(expectedField,
                    bounds(R.id.terminal_toolbar_text_input)));
                Rect actualClose = device.findObject(By.res(CHROME, "close_button")).getVisibleBounds();
                assertTrue("Custom Tab close button must not move", expectedClose.equals(actualClose));
                assertTrue("overlay must stay with floating keyboard", overlayOnScreen());
                shell("input text floating_field");
                await("typed text in the floating field", () -> onActivity(a ->
                    ((EditText) a.findViewById(R.id.terminal_toolbar_text_input)).getText()
                        .toString().contains("floating_field")));
                assertOverlayRemainsWhileCustomTabIsAbove("after text reached the floating field");
                closeKeyboard();
                await("floating keyboard closed", () -> !keyboardShown());
                assertOverlayRemainsWhileCustomTabIsAbove("after the floating keyboard closed");
            } finally {
                closeKeyboard();
                if (!savedIme.isEmpty() && !savedIme.equals("null")) shell("ime set " + savedIme);
                shell("ime disable " + testIme);
            }
        });

        check("c-keyboard-toggle", () -> {
            ensureOverlay("/page?step=ck");
            boolean before = keyboardShown();
            tap(R.id.terminal_toolbar_keyboard_toggle_button, 0.5f, 0.5f);
            await("keyboard visibility toggled", () -> keyboardShown() != before);
            assertTrue("overlay must stay after keyboard toggle", overlayOnScreen());
            assertTrue("Chrome must stay above after keyboard toggle", chromeInFront());
            tap(R.id.terminal_toolbar_keyboard_toggle_button, 0.5f, 0.5f);
            await("keyboard visibility toggled back", () -> keyboardShown() == before);
            assertTrue("overlay must stay after keyboard toggle back", overlayOnScreen());
            assertTrue("Chrome must stay above after keyboard toggle back", chromeInFront());
            assertOverlayRemainsWhileCustomTabIsAbove("after keyboard toggle back");
            closeKeyboard();
            await("keyboard closed after keyboard toggle", () -> !keyboardShown());
            assertOverlayRemainsWhileCustomTabIsAbove("after the keyboard closed");
        });

        check("d-terminal-typing", () -> {
            ensureOverlay("/page?step=d");
            for (int round = 1; round <= 5; round++) {
                tap(R.id.terminal_view, 0.5f, 0.7f);
                await("keyboard open in round " + round, this::keyboardShown);
                shell("input text r" + round);
                String typed = "r" + round;
                await("typed text of round " + round, () -> transcript().contains(typed));
                assertOverlayRemainsWhileCustomTabIsAbove("after terminal text round " + round);
                for (int sample = 0; sample < 10; sample++) {
                    SystemClock.sleep(300);
                    assertTrue("overlay left the screen in round " + round, overlayOnScreen());
                }
            }
            closeKeyboard();
            await("terminal typing keyboard closed", () -> !keyboardShown());
            assertOverlayRemainsWhileCustomTabIsAbove("after terminal typing keyboard closed");
            screenshot("cct-d-terminal-typing");
            shell("input keyevent KEYCODE_ENTER");
        });

        check("e-history", () -> {
            ensureOverlay("/page?step=eh");
            tap(R.id.terminal_toolbar_text_input_history_button, 0.5f, 0.5f);
            boolean shown = device.wait(Until.hasObject(By.textContains("echo_from_field")), WAIT_MILLIS);
            screenshot("cct-e-history");
            assertTrue("history dialog must list the sent text", shown);
            assertTrue("Chrome must stay under the history dialog", chromeInFront());
            device.pressBack();
            assertTrue("history dialog must close",
                device.wait(Until.gone(By.textContains("echo_from_field")), WAIT_MILLIS));
        });
        check("e-session-list", () -> {
            addSecondSession();
            ensureOverlay("/page?step=el");
            tap(R.id.terminal_toolbar_session_sheet_button, 0.5f, 0.5f);
            boolean shown = device.wait(
                Until.hasObject(By.res(packageName, "session_list_bottom_sheet_title")), WAIT_MILLIS);
            SystemClock.sleep(1000);
            screenshot("cct-e-session-list");
            assertTrue("session list must be visible", shown);
            assertTrue("Chrome must stay under the session list", chromeInFront());
            onActivity(activity -> {
                Field field = TermuxActivity.class.getDeclaredField("mSessionListBottomSheetController");
                field.setAccessible(true);
                ((com.termux.app.terminal.SessionListBottomSheetController) field.get(activity)).hide();
                activity.findViewById(R.id.terminal_toolbar_icon_button_scroll).scrollTo(0, 0);
                return null;
            });
            SystemClock.sleep(1000);
        });
        check("e-previous-next", () -> {
            ensureOverlay("/page?step=es");
            switchSessionWith(R.id.terminal_toolbar_previous_session_button, "cct-e-previous-session");
            switchSessionWith(R.id.terminal_toolbar_next_session_button, "cct-e-next-session");
        });
        check("e-calling-session", () -> {
            ensureOverlay("/page?step=ec");
            if (SECOND_SESSION_NAME.equals(currentSessionName()))
                switchSessionWith(R.id.terminal_toolbar_previous_session_button, "cct-e-before-calling");
            onActivity(activity -> {
                activity.getSessionNewActivityStore().recordExplicitCall(SECOND_SESSION_NAME,
                    System.currentTimeMillis(), "call", "call-" + System.nanoTime());
                return null;
            });
            SystemClock.sleep(3000);
            tap(R.id.terminal_toolbar_jump_to_calling_session_button, 0.5f, 0.5f);
            await("calling session displayed", () -> SECOND_SESSION_NAME.equals(currentSessionName()));
            SystemClock.sleep(2000);
            screenshot("cct-e-calling-session");
            assertTrue("overlay must stay after jumping to the calling session", overlayOnScreen());
        });
        onActivity(activity -> {
            activity.getSessionNewActivityStore().purgeSession(SECOND_SESSION_NAME);
            return null;
        });

        check("f-browser-button", () -> {
            ensureOverlay("/page?step=f");
            tap(R.id.terminal_toolbar_browser_toggle_button, 0.5f, 0.5f);
            await("HS Termux in front", this::termuxInFront);
            await("overlay gone", () -> !overlayOnScreen());
            await("in-app browser visible",
                () -> onActivity(a -> a.getTermuxBrowserController().isBrowserVisible()));
            SystemClock.sleep(1500);
            screenshot("cct-f-browser-button");
            int[] pager = bounds(R.id.terminal_toolbar_view_pager);
            int expectedPagerTop = browserParts.get(R.id.terminal_toolbar_view_pager)[1];
            note("browser button toolbar=" + rect(pager) + " expectedTop=" + expectedPagerTop);
            assertEquals("the toolbar must stay at the bottom of the HS Termux screen",
                expectedPagerTop, pager[1]);
            onActivity(activity -> {
                activity.getTermuxBrowserController().showTerminal();
                return null;
            });
            closeCustomTabs();
        });

        check("f-settings-button", () -> {
            ensureOverlay("/page?step=fs");
            tap(R.id.terminal_toolbar_session_sheet_button, 0.5f, 0.5f);
            assertTrue("session list must be visible", device.wait(
                Until.hasObject(By.res(packageName, "session_list_bottom_sheet_title")), WAIT_MILLIS));
            tap(R.id.session_list_bottom_sheet_settings_button, 0.5f, 0.5f);
            await("HS Termux settings in front", this::settingsInFront);
            await("overlay gone", () -> !overlayOnScreen());
            assertTrue("Chrome must not be in front of the settings", !chromeInFront());
            assertTrue("settings screen must be visible",
                device.wait(Until.hasObject(By.res(packageName, "settings")), WAIT_MILLIS));
            SystemClock.sleep(1500);
            screenshot("cct-f-settings-button");
            device.pressBack();
            await("HS Termux in front", this::termuxInFront);
            await("terminal toolbar visible",
                () -> onActivity(a -> a.findViewById(R.id.terminal_toolbar_view_pager).isShown()));
            onActivity(activity -> {
                activity.findViewById(R.id.terminal_toolbar_icon_button_scroll).scrollTo(0, 0);
                return null;
            });
            closeCustomTabs();
        });
        check("f-tab-list-button", () -> {
            ensureOverlay("/page?step=ft");
            tap(R.id.terminal_toolbar_right_drawer_toggle_button, 0.5f, 0.5f);
            await("HS Termux in front", this::termuxInFront);
            await("overlay gone", () -> !overlayOnScreen());
            await("tab list drawer open", () -> onActivity(a -> a.getDrawer().isDrawerOpen(
                com.termux.app.handedness.TabDrawerEdge.currentGravity(a.getDrawer()))));
            SystemClock.sleep(1500);
            screenshot("cct-f-tab-list-button");
            onActivity(a -> {
                a.getDrawer().closeDrawers();
                a.findViewById(R.id.terminal_toolbar_icon_button_scroll).scrollTo(0, 0);
                return null;
            });
            closeCustomTabs();
        });

        check("g-url-in-overlay", () -> {
            ensureOverlay("/page?step=g1");
            tapTerminalUrl(server.url("/second?step=g2"));
            await("keyboard closed under the new Custom Tab", () -> !keyboardShown());
            assertCustomTabShowsLoggedInPage("step=g2");
            SystemClock.sleep(3000);
            screenshot("cct-g-url-in-overlay");
            assertTrue("overlay must stay after tapping a URL in it", overlayOnScreen());
        });

        check("h-home-and-return", () -> {
            ensureOverlay("/page?step=h");
            int[] beforeHome = overlayBounds();
            device.pressHome();
            await("overlay hidden on the home screen", () -> !overlayOnScreen());
            SystemClock.sleep(1000);
            screenshot("cct-h-home");
            await("Custom Tab back in front", () -> {
                bringTaskToFront();
                SystemClock.sleep(1000);
                return chromeInFront();
            });
            await("overlay shown again", this::overlayOnScreen);
            SystemClock.sleep(1500);
            screenshot("cct-h-returned");
            int[] returned = overlayBounds();
            note("overlay before home=" + rect(beforeHome) + " returned=" + rect(returned));
            assertTrue("overlay must come back with the same bounds: before " + rect(beforeHome)
                + " returned " + rect(returned), Arrays.equals(beforeHome, returned));
        });
        check("h-close-tab", () -> {
            closeCustomTabs();
            onActivity(activity -> {
                activity.getTermuxTerminalSessionClient().setCurrentSession(
                    activity.getTermuxService().getTerminalSessionForHandle(terminalPartsSession));
                return null;
            });
            SystemClock.sleep(1000);
            ensureOverlay("/page?step=x");
            closeTabsWithCloseButton();
            await("overlay removed", () -> !overlayOnScreen());
            SystemClock.sleep(1500);
            screenshot("cct-h-closed");
            Map<Integer, int[]> restored = partBounds();
            assertSameBounds("after closing the tab", terminalParts, restored, 0);
            tap(R.id.terminal_toolbar_text_input, 0.5f, 0.5f);
            await("keyboard open", this::keyboardShown);
            SystemClock.sleep(1000);
            shell("input text after_close");
            closeKeyboard();
            tap(R.id.terminal_toolbar_enter_button, 0.5f, 0.5f);
            await("field and send button work", () -> transcript().contains("after_close"));
            shell("settings put secure show_ime_with_hard_keyboard 0");
            tap(R.id.terminal_view, 0.5f, 0.5f);
            SystemClock.sleep(1000);
            shell("input text in_terminal");
            await("terminal accepts typing", () -> transcript().contains("in_terminal"));
            screenshot("cct-h-working-after-close");
            shell("settings put secure show_ime_with_hard_keyboard 1");
            closeKeyboard();
            tap(R.id.terminal_toolbar_text_input_history_button, 0.5f, 0.5f);
            assertTrue("history dialog must appear after closing the tab",
                device.wait(Until.hasObject(By.textContains("after_close")), WAIT_MILLIS));
            device.pressBack();
            assertTrue("history dialog must close after closing the tab",
                device.wait(Until.gone(By.textContains("after_close")), WAIT_MILLIS));
            tap(R.id.terminal_toolbar_session_sheet_button, 0.5f, 0.5f);
            assertTrue("session list must appear after closing the tab", device.wait(
                Until.hasObject(By.res(packageName, "session_list_bottom_sheet_title")), WAIT_MILLIS));
            onActivity(activity -> {
                activity.getSessionListBottomSheetController().hide();
                return null;
            });
            closeKeyboard();
            onActivity(activity -> {
                activity.findViewById(R.id.terminal_toolbar_icon_button_scroll).scrollTo(0, 0);
                return null;
            });
            SystemClock.sleep(500);
            assertSameBounds("after closing the tab at the end", terminalParts, partBounds(), 0);
        });

        check("e-owner-call-and-microphone", () -> {
            String previousDefinition = onActivity(a -> a.getPreferences().getSessionDefinitionUrl());
            ownerCallServer = new LocalOwnerCallServer(
                LocalOwnerCallServer.ownerCallDocument("2026-08-14T04:27:00Z", "the owner is being called"));
            ownerCallServer.start();
            try {
                onActivity(activity -> {
                    activity.getTermuxTerminalSessionClient().addNewSession(true, LocalOwnerCallServer.SESSION_URL);
                    activity.getPreferences().setSessionDefinitionUrl(ownerCallServer.indexUrl());
                    activity.loadSessionsFromDefinition();
                    return null;
                });
                await("calling session loaded", () -> LocalOwnerCallServer.SESSION_URL.equals(currentSessionName()));
                ensureOverlay("/page?step=eo");
                onActivity(activity -> {
                    activity.getSessionNewActivityStore().recordExplicitCall(LocalOwnerCallServer.SESSION_URL,
                        System.currentTimeMillis(), "the owner is being called", "call-" + System.nanoTime());
                    activity.showUnansweredOwnerCallsOfDisplayedSession();
                    return null;
                });
                assertTrue("owner call close button must be visible in the overlay", device.wait(Until.hasObject(
                    By.res(packageName, "owner_call_dialog_close_button")), WAIT_MILLIS));
                assertTrue("owner call dialog must be visible in the overlay", onActivity(a ->
                    a.findViewById(R.id.owner_call_dialog).isShown()));
                int[] ownerCallBounds = bounds(R.id.owner_call_dialog);
                int[] currentOverlayBounds = overlayBounds();
                assertTrue("owner call dialog must be inside the overlay",
                    ownerCallBounds[0] >= currentOverlayBounds[0]
                        && ownerCallBounds[1] >= currentOverlayBounds[1]
                        && ownerCallBounds[0] + ownerCallBounds[2]
                            <= currentOverlayBounds[0] + currentOverlayBounds[2]
                        && ownerCallBounds[1] + ownerCallBounds[3]
                            <= currentOverlayBounds[1] + currentOverlayBounds[3]);
                assertTrue("Chrome must stay above the owner call dialog", chromeInFront());
                screenshot("cct-e-owner-call");
                device.findObject(By.res(packageName, "owner_call_dialog_close_button")).click();
                await("owner call dialog closed", () -> !onActivity(a -> a.findViewById(R.id.owner_call_dialog).isShown()));
                shell("pm grant " + packageName + " android.permission.RECORD_AUDIO");
                AtomicBoolean started = new AtomicBoolean();
                VoiceConsoleRuntime.Listener listener = value -> {
                    if (value) started.set(true);
                };
                instrumentation.runOnMainSync(() -> VoiceConsoleRuntime.addListener(listener));
                try {
                    tap(R.id.terminal_toolbar_voice_console_button, 0.5f, 0.5f);
                    await("voice console started", started::get);
                    assertTrue("overlay must stay while voice console runs", overlayOnScreen());
                    assertTrue("Chrome must stay above while voice console runs", chromeInFront());
                    screenshot("cct-e-voice-console");
                } finally {
                    instrumentation.runOnMainSync(() -> {
                        VoiceConsoleRuntime.stop();
                        VoiceConsoleRuntime.removeListener(listener);
                    });
                }
            } finally {
                CallingSessionRemove.removeEveryCallingSession(scenario);
                onActivity(activity -> {
                    activity.getPreferences().setSessionDefinitionUrl(previousDefinition);
                    return null;
                });
                if (ownerCallServer != null) { ownerCallServer.stop(); ownerCallServer = null; }
                closeCustomTabs();
            }
        });

        finish("cct-results.txt");
    }

    @Test
    public void tappedTerminalUrlWithoutOverlayPermissionOpensTheSettingsScreen() throws Exception {
        shell("appops set " + packageName + " SYSTEM_ALERT_WINDOW deny");
        launchTermux();
        check("i-permission-missing", () -> {
            tapTerminalUrl(server.url("/page?step=i"));
            await("overlay permission settings in front",
                () -> resumedActivity().contains("com.android.settings"));
            SystemClock.sleep(2000);
            screenshot("cct-i-permission-missing");
            device.pressBack();
        });
        finish("cct-results-permission.txt");
    }

    private void check(String name, Check body) {
        try {
            body.run();
            note("PASS " + name);
        } catch (Exception | AssertionError failure) {
            note("FAIL " + name + ": " + failure);
            Log.e(LOG_TAG, "FAIL " + name, failure);
            failures.add(name + ": " + failure.getMessage());
            try {
                screenshot("cct-failure-" + name);
                writeFile("cct-failure-" + name + "-logcat.txt",
                    shell("logcat -d -t 800").getBytes(StandardCharsets.UTF_8));
                ByteArrayOutputStream hierarchy = new ByteArrayOutputStream();
                device.dumpWindowHierarchy(hierarchy);
                writeFile("cct-failure-" + name + "-windows.xml", hierarchy.toByteArray());
            } catch (Exception diagnosticsFailure) {
                Log.e(LOG_TAG, "diagnostics failed for " + name, diagnosticsFailure);
            }
        }
    }

    private void finish(String reportName) throws IOException {
        writeFile(reportName, report.toString().getBytes(StandardCharsets.UTF_8));
        assertTrue("failed checks:\n" + String.join("\n", failures), failures.isEmpty());
    }

    private void note(String line) {
        Log.i(LOG_TAG, line);
        report.append(line).append('\n');
    }

    private void prepareChrome() throws Exception {
        File staged = new File(screenshotDirectory(), "chrome-command-line");
        try (FileOutputStream stream = new FileOutputStream(staged)) {
            stream.write("chrome --disable-fre --no-default-browser-check --no-first-run\n"
                .getBytes(StandardCharsets.UTF_8));
        }
        shell("am force-stop " + CHROME);
        shell("am set-debug-app --persistent " + CHROME);
        shell("cp " + staged.getAbsolutePath() + " " + COMMAND_LINE_FILE);
        shell("chmod 644 " + COMMAND_LINE_FILE);
        assertTrue(staged.delete());
    }

    private void logInWithChrome() throws Exception {
        shell("am start -W -a android.intent.action.VIEW -d " + server.url("/login?step=login")
            + " -n " + CHROME + "/com.google.android.apps.chrome.Main");
        await("Chrome loads the login page", () -> server.request("step=login") != null);
        SystemClock.sleep(3000);
        screenshot("cct-setup-chrome-login");
        device.pressHome();
    }

    private void launchTermux() throws Exception {
        scenario = ActivityScenario.launch(TermuxActivity.class);
        await("terminal ready", 120000, () -> onActivity(activity ->
            activity.getTerminalView().getHeight() > 0 && activity.getCurrentSession() != null
                && activity.getCurrentSession().getEmulator() != null));
        onActivity(activity -> {
            byte[] probe = "echo shell_ready_$((40+2))\r".getBytes(StandardCharsets.UTF_8);
            activity.getCurrentSession().write(probe, 0, probe.length);
            return null;
        });
        try {
            await("shell readiness probe", 120000, () -> transcript().contains("shell_ready_42"));
        } catch (AssertionError failure) {
            String currentTranscript = transcript();
            String tail = currentTranscript.substring(Math.max(0, currentTranscript.length() - 1000));
            String sessionState = onActivity(activity -> {
                TerminalSession session = activity.getCurrentSession();
                return "running=" + session.isRunning() + ", exitStatus=" + session.getExitStatus();
            });
            screenshot("cct-failure-launch");
            throw new AssertionError("shell readiness probe failed; transcript tail=" + tail
                + "; " + sessionState, failure);
        }
    }

    private void closeKeyboard() throws Exception {
        onActivity(activity -> {
            InputMethodManager manager = (InputMethodManager) activity.getSystemService(
                Context.INPUT_METHOD_SERVICE);
            manager.hideSoftInputFromWindow(
                activity.findViewById(R.id.terminal_toolbar_text_input).getWindowToken(), 0);
            return null;
        });
        await("keyboard closed", () -> !keyboardShown());
        SystemClock.sleep(1000);
    }

    private void addSecondSession() throws Exception {
        onActivity(activity -> {
            activity.getTermuxTerminalSessionClient().addNewSession(true, SECOND_SESSION_NAME);
            return null;
        });
        await("second session ready", () -> onActivity(activity ->
            SECOND_SESSION_NAME.equals(activity.getCurrentSession().mSessionName)
                && activity.getCurrentSession().getEmulator() != null));
    }

    private void switchSessionWith(int buttonId, String screenshotName) throws Exception {
        String before = onActivity(a -> a.getCurrentSession().mHandle);
        tap(buttonId, 0.5f, 0.5f);
        await("session switched", () -> !before.equals(onActivity(a -> a.getCurrentSession().mHandle)));
        SystemClock.sleep(2000);
        screenshot(screenshotName);
        assertTrue("terminal must show the switched session",
            onActivity(a -> a.getTerminalView().mTermSession == a.getCurrentSession()));
        assertTrue("overlay must stay after switching", overlayOnScreen());
        assertTrue("Chrome must stay above after switching", chromeInFront());
    }

    private String currentSessionName() throws Exception {
        return onActivity(a -> String.valueOf(a.getCurrentSession().mSessionName));
    }

    private void tapTerminalUrl(String url) throws Exception {
        await("terminal view ready for the tap", () -> onActivity(a ->
            a.getTerminalView().isShown() && a.getTerminalView().getHeight() > 0));
        SystemClock.sleep(500);
        int[] point = onActivity(activity -> {
            TerminalSession session = activity.getCurrentSession();
            byte[] output = ("\u001b[2J\u001b[H" + url + "\r\n").getBytes(StandardCharsets.UTF_8);
            session.getEmulator().append(output, output.length);
            activity.getTerminalView().setTopRow(0);
            activity.getTerminalView().onScreenUpdated();
            assertTrue("the URL must be on the first row", session.getEmulator().getScreen()
                .getSelectedText(0, 0, session.getEmulator().mColumns, 0).startsWith("http://"));
            long now = SystemClock.uptimeMillis();
            int first = -1;
            int last = -1;
            for (int y = 0; y < activity.getTerminalView().getHeight(); y++) {
                MotionEvent probe = MotionEvent.obtain(now, now, MotionEvent.ACTION_MOVE, 60f, y, 0);
                int row = activity.getTerminalView().getColumnAndRow(probe, true)[1];
                probe.recycle();
                if (row == 0) {
                    if (first < 0) first = y;
                    last = y;
                } else if (first >= 0) {
                    break;
                }
            }
            assertTrue("row 0 must be on screen", first >= 0);
            int[] location = new int[2];
            activity.getTerminalView().getLocationOnScreen(location);
            return new int[]{location[0] + 60, location[1] + (first + last) / 2};
        });
        SystemClock.sleep(500);
        assertTrue(device.click(point[0], point[1]));
    }

    private void assertCustomTabShowsLoggedInPage(String marker) throws Exception {
        await("Chrome requests the tapped URL", () -> server.request(marker) != null);
        assertTrue("Chrome must send the logged-in cookie", server.request(marker).loggedIn);
        await("Chrome Custom Tab in front", this::chromeInFront);
        await("overlay on screen", this::overlayOnScreen);
        SystemClock.sleep(2000);
        assertTrue("Custom Tab close button must be present",
            device.hasObject(By.res(CHROME, "close_button")));
        UiObject2 chromeTooltip = device.findObject(By.textContains("Minimize tab"));
        if (chromeTooltip != null) {
            chromeTooltip.click();
            assertTrue("Chrome tooltip must close", device.wait(
                Until.gone(By.textContains("Minimize tab")), WAIT_MILLIS));
        }
        assertTrue("page text 'logged in' must be on screen", seeText("logged in"));
    }

    private void ensureOverlay(String path) throws Exception {
        if (chromeInFront() && overlayOnScreen()) return;
        bringTermuxToFront();
        onActivity(activity -> {
            activity.getTermuxBrowserController().showTerminal();
            return null;
        });
        String url = server.url(path);
        tapTerminalUrl(url);
        await("Custom Tab in front", this::chromeInFront);
        await("overlay on screen", this::overlayOnScreen);
        SystemClock.sleep(1500);
    }

    private void closeCustomTabs() throws Exception {
        if (!chromeInFront()) bringTaskToFront();
        SystemClock.sleep(1000);
        if (chromeInFront()) closeTabsWithCloseButton();
        bringTermuxToFront();
        await("overlay removed", () -> !overlayOnScreen());
        SystemClock.sleep(1000);
    }

    private void closeTabsWithCloseButton() throws Exception {
        for (int attempt = 0; attempt < 6 && chromeInFront(); attempt++) {
            UiObject2 close = device.wait(Until.findObject(By.res(CHROME, "close_button")), WAIT_MILLIS);
            assertNotNull("Custom Tab close button", close);
            close.click();
            SystemClock.sleep(1500);
        }
        await("HS Termux in front after closing", this::termuxInFront);
    }

    private void bringTaskToFront() {
        ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        manager.getAppTasks().get(0).moveToFront();
    }

    private void bringTermuxToFront() throws Exception {
        if (termuxInFront()) return;
        context.startActivity(new Intent(context, TermuxActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        await("HS Termux in front", this::termuxInFront);
    }

    private String resumedActivity() throws IOException {
        for (String line : shell("dumpsys activity activities").split("\n")) {
            if (line.contains("mResumedActivity") || line.contains("topResumedActivity"))
                return line;
        }
        return "";
    }

    private boolean chromeInFront() throws IOException {
        return resumedActivity().contains(CHROME + "/");
    }

    private boolean termuxInFront() throws IOException {
        return resumedActivity().contains("/com.termux.app.TermuxActivity")
            || resumedActivity().contains("/.app.TermuxActivity");
    }

    private boolean settingsInFront() throws IOException {
        return resumedActivity().contains("/com.termux.app.activities.SettingsActivity")
            || resumedActivity().contains("/.app.activities.SettingsActivity");
    }

    private boolean keyboardShown() throws IOException {
        return shell("dumpsys input_method").contains("mInputShown=true");
    }

    private int keyboardTop() {
        for (AccessibilityWindowInfo window : automation.getWindows()) {
            if (window.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                Rect area = new Rect();
                window.getBoundsInScreen(area);
                return area.top;
            }
        }
        throw new AssertionError("no keyboard window on screen");
    }

    private boolean seeText(String text) {
        if (Build.VERSION.SDK_INT >= 34) automation.clearCache();
        BySelector byText = By.text(text);
        return device.wait(Until.hasObject(byText), 10000) || device.hasObject(By.desc(text));
    }

    private static View overlayRoot(TermuxActivity activity) throws Exception {
        Field overlayField = TermuxActivity.class.getDeclaredField("mTerminalSessionOverlay");
        overlayField.setAccessible(true);
        Object overlay = overlayField.get(activity);
        Field rootField = TerminalSessionOverlay.class.getDeclaredField("overlayRoot");
        rootField.setAccessible(true);
        return (View) rootField.get(overlay);
    }

    private boolean overlayOnScreen() throws Exception {
        return onActivity(activity -> {
            View root = overlayRoot(activity);
            return root.isAttachedToWindow() && root.getWindowVisibility() == View.VISIBLE
                && root.isShown();
        });
    }

    private void assertOverlayRemainsWhileCustomTabIsAbove(String afterAction) throws Exception {
        assertTrue("overlay must remain shown " + afterAction, overlayOnScreen());
        assertTrue("Chrome Custom Tab must remain above the overlay " + afterAction,
            chromeInFront());
    }

    private int[] overlayBounds() throws Exception {
        return onActivity(activity -> boundsOf(overlayRoot(activity)));
    }

    private static int[] boundsOf(View view) {
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        return new int[]{location[0], location[1], view.getWidth(), view.getHeight()};
    }

    private int[] bounds(int id) throws Exception {
        return onActivity(activity -> boundsOf(activity.findViewById(id)));
    }

    private Map<Integer, int[]> partBounds() throws Exception {
        return onActivity(activity -> {
            Map<Integer, int[]> parts = new LinkedHashMap<>();
            for (int id : PART_IDS) {
                View view = activity.findViewById(id);
                if (view != null && view.isShown() && view.getWidth() > 0 && view.getHeight() > 0)
                    parts.put(id, boundsOf(view));
            }
            return parts;
        });
    }

    private void assertOverlayMatchesBaseline(Map<Integer, int[]> baseline, int terminalTop)
            throws Exception {
        int tolerance = Math.round(4 * context.getResources().getDisplayMetrics().density);
        int[] overlay = overlayBounds();
        Map<Integer, int[]> parts = partBounds();
        note("overlay=" + rect(overlay) + " baselineTerminalTop=" + terminalTop
            + " tolerance=" + tolerance + " parts=" + describe(parts));
        assertTrue("overlay top " + overlay[1] + " must equal the baseline terminal top "
            + terminalTop, Math.abs(overlay[1] - terminalTop) <= tolerance);
        assertSameBounds("in the overlay", baseline, parts, tolerance);
    }

    private void assertSameBounds(String when, Map<Integer, int[]> expected,
                                  Map<Integer, int[]> actual, int tolerance) {
        List<String> differences = new ArrayList<>();
        for (Map.Entry<Integer, int[]> entry : expected.entrySet()) {
            String name = context.getResources().getResourceEntryName(entry.getKey());
            int[] found = actual.get(entry.getKey());
            if (found == null) {
                differences.add(name + " is missing");
                continue;
            }
            for (int index = 0; index < 4; index++) {
                if (Math.abs(found[index] - entry.getValue()[index]) > tolerance) {
                    differences.add(name + " " + rect(entry.getValue()) + " became " + rect(found));
                    break;
                }
            }
        }
        assertTrue("parts differ " + when + ": " + differences, differences.isEmpty());
    }

    private static String rect(int[] bounds) {
        return "[x=" + bounds[0] + ",y=" + bounds[1] + ",w=" + bounds[2] + ",h=" + bounds[3] + "]";
    }

    private String describe(Map<Integer, int[]> parts) {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<Integer, int[]> entry : parts.entrySet()) {
            text.append(context.getResources().getResourceEntryName(entry.getKey()))
                .append(rect(entry.getValue())).append(' ');
        }
        return text.toString();
    }

    private void tap(int id, float horizontal, float vertical) throws Exception {
        await("view " + context.getResources().getResourceEntryName(id) + " on screen",
            () -> onActivity(a -> {
                View view = a.findViewById(id);
                return view != null && view.isShown() && view.getWidth() > 0 && view.getHeight() > 0;
            }));
        onActivity(a -> {
            View view = a.findViewById(id);
            view.requestRectangleOnScreen(new Rect(0, 0, view.getWidth(), view.getHeight()), true);
            return null;
        });
        SystemClock.sleep(300);
        int[] bounds = bounds(id);
        assertTrue("click must be injected", device.click(bounds[0] + Math.round(bounds[2] * horizontal),
            bounds[1] + Math.round(bounds[3] * vertical)));
    }

    private String transcript() throws Exception {
        return onActivity(a -> a.getCurrentSession().getEmulator().getScreen().getTranscriptText()
            .replace("\n", ""));
    }

    private <T> T onActivity(ActivityFunction<T> function) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> thrown = new AtomicReference<>();
        scenario.onActivity(activity -> {
            try {
                result.set(function.apply(activity));
            } catch (Exception exception) {
                thrown.set(exception);
            }
        });
        if (thrown.get() != null) throw thrown.get();
        return result.get();
    }

    private void await(String what, Condition condition) throws Exception {
        await(what, WAIT_MILLIS, condition);
    }

    private void await(String what, long timeoutMillis, Condition condition) throws Exception {
        long deadline = SystemClock.uptimeMillis() + timeoutMillis;
        while (!condition.holds()) {
            if (SystemClock.uptimeMillis() > deadline)
                throw new AssertionError("timed out waiting for " + what);
            SystemClock.sleep(200);
        }
    }

    private String shell(String command) throws IOException {
        ParcelFileDescriptor descriptor = automation.executeShellCommand(command);
        try (InputStream input = new ParcelFileDescriptor.AutoCloseInputStream(descriptor)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private String overlayMode() throws IOException {
        String output = shell("appops get " + packageName + " SYSTEM_ALERT_WINDOW");
        int colon = output.indexOf(':');
        if (colon < 0) return "default";
        String mode = output.substring(colon + 1).trim().split("[;\\s]", 2)[0];
        return mode.isEmpty() ? "default" : mode;
    }

    private static File screenshotDirectory() {
        File directory = new File(Environment.getExternalStorageDirectory(),
            "termux-instrumentation-screenshots");
        if (!directory.exists()) assertTrue(directory.mkdirs());
        return directory;
    }

    private static void writeFile(String name, byte[] content) throws IOException {
        try (FileOutputStream stream = new FileOutputStream(new File(screenshotDirectory(), name))) {
            stream.write(content);
        }
    }

    private void screenshot(String name) throws IOException {
        Bitmap bitmap = automation.takeScreenshot();
        assertNotNull("device screenshot " + name, bitmap);
        try (FileOutputStream stream =
                 new FileOutputStream(new File(screenshotDirectory(), name + ".png"))) {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream));
        }
    }

    private static final class PageRequest {
        final boolean loggedIn;

        PageRequest(boolean loggedIn) {
            this.loggedIn = loggedIn;
        }
    }

    private static final class PageServer {
        private final ServerSocket socket;
        private final List<String[]> requests = new CopyOnWriteArrayList<>();

        PageServer() throws IOException {
            socket = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
            Thread acceptor = new Thread(() -> {
                while (!socket.isClosed()) {
                    try {
                        Socket client = socket.accept();
                        new Thread(() -> serve(client)).start();
                    } catch (IOException exception) {
                        if (!socket.isClosed()) Log.e(LOG_TAG, "accept failed", exception);
                    }
                }
            });
            acceptor.start();
        }

        String url(String path) {
            return "http://127.0.0.1:" + socket.getLocalPort() + path;
        }

        PageRequest request(String marker) {
            for (String[] request : requests) {
                if (request[0].endsWith(marker)) return new PageRequest(request[1] != null);
            }
            return null;
        }

        void close() throws IOException {
            socket.close();
        }

        private void serve(Socket client) {
            try (Socket connection = client) {
                connection.setSoTimeout(10000);
                BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.ISO_8859_1));
                String requestLine = reader.readLine();
                if (requestLine == null) return;
                String path = requestLine.split(" ")[1];
                String cookie = null;
                String header;
                while ((header = reader.readLine()) != null && !header.isEmpty()) {
                    if (header.toLowerCase(java.util.Locale.ROOT).startsWith("cookie:")
                            && header.contains("overlaytest=1")) cookie = header;
                }
                boolean login = path.startsWith("/login");
                requests.add(new String[]{path, cookie});
                StringBuilder body = new StringBuilder("<!DOCTYPE html><html><head>"
                    + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                    + "<title>overlay test</title></head><body>");
                body.append("<p>").append(login || cookie != null ? "logged in" : "not logged in")
                    .append("</p><p><a href=\"/second?step=link\">second page</a></p>");
                for (int line = 1; line <= 30; line++) body.append("<p>page line ").append(line).append("</p>");
                body.append("</body></html>");
                byte[] content = body.toString().getBytes(StandardCharsets.UTF_8);
                String head = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n"
                    + "Cache-Control: no-store\r\nConnection: close\r\n"
                    + (login ? "Set-Cookie: overlaytest=1; Max-Age=3600; Path=/\r\n" : "")
                    + "Content-Length: " + content.length + "\r\n\r\n";
                OutputStream output = connection.getOutputStream();
                output.write(head.getBytes(StandardCharsets.ISO_8859_1));
                output.write(content);
                output.flush();
            } catch (IOException exception) {
                Log.w(LOG_TAG, "request failed", exception);
            }
        }
    }
}
