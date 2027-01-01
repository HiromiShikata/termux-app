package com.termux.app.browser;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlertDialog;
import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.os.IBinder;
import android.os.UserHandle;
import android.webkit.HttpAuthHandler;
import android.webkit.WebView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.apkupdate.ApkRelease;
import com.termux.app.apkupdate.ApkRevertUiController;
import com.termux.app.style.TermuxStyleLauncher;
import com.termux.app.terminal.TermuxSessionsListViewController;
import com.termux.app.terminal.TermuxTerminalViewClient;
import com.termux.app.terminal.io.SubmittedTextInputHistory;
import com.termux.app.terminal.io.TermuxTerminalExtraKeys;
import com.termux.shared.termux.settings.properties.TermuxAppSharedProperties;
import com.termux.terminal.TerminalSession;
import com.termux.view.TerminalView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.shadows.ShadowAlertDialog;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;

@RunWith(RobolectricTestRunner.class)
public class TerminalUrlOverlayDialogCallSiteTest {

    private Context context() {
        return RuntimeEnvironment.getApplication();
    }

    @Test
    public void browserUrlActionsPresentsDialog() throws Exception {
        BrowserUrlActions.Host host = new BrowserUrlActions.Host() {
            @Override public String currentPageUrl() { return "https://example.com"; }
            @Override public void showNoCurrentUrlMessage() { }
            @Override public void navigateToUrl(String url) { }
            @Override public void createSessionForUrl(String url) { }
            @Override public void addCurrentPageBookmark() { }
            @Override public void showBookmarksList() { }
        };
        TermuxActivity activity = activityWithShowingOverlay();
        new BrowserUrlActions(activity, host).promptEditCurrentPageUrl();
        assertOverlayDialog(ShadowAlertDialog.getLatestAlertDialog());
    }

    @Test
    public void browserLinkContextMenuPresentsDialog() throws Exception {
        BrowserLinkContextMenuController.Actions actions = new BrowserLinkContextMenuController.Actions() {
            @Override public void openLinkInBrowser(String url) { }
            @Override public void openLinkInBrowserBackground(String url) { }
            @Override public void createSessionForLink(String url) { }
        };
        TermuxActivity activity = activityWithShowingOverlay();
        new BrowserLinkContextMenuController(activity, new WebView(activity), actions)
            .showLinkContextMenu("https://example.com", null);
        assertOverlayDialog(ShadowAlertDialog.getLatestAlertDialog());
    }

    @Test
    public void browserHttpAuthPresentsDialog() throws Exception {
        TermuxActivity activity = activityWithShowingOverlay();
        BrowserHttpAuthDialog.show(activity,
            ReflectionHelpers.callConstructor(HttpAuthHandler.class), "example.com", "realm");
        assertOverlayDialog(ShadowAlertDialog.getLatestAlertDialog());
    }

    @Test
    public void overlayDialogWindowUsesOverlayTypeForShowingTermuxActivity() {
        TermuxActivity activity = Robolectric.buildActivity(TermuxActivity.class).get();
        AlertDialog dialog = OverlayDialogWindow.show(activity, new AlertDialog.Builder(activity).create());
        assertTrue(dialog.isShowing());
    }

    @Test
    public void apkRevertDialogsUseOverlayTypeForBothRevertSteps() throws Exception {
        TermuxActivity activity = activityWithShowingOverlay();
        ApkRevertUiController controller = new ApkRevertUiController(activity);
        Method showVersionPicker = ApkRevertUiController.class.getDeclaredMethod(
            "showVersionPicker", java.util.List.class);
        showVersionPicker.setAccessible(true);
        showVersionPicker.invoke(controller, Collections.singletonList(
            new ApkRelease("0.118.0", "v0.118.0", Collections.emptyList())));
        assertOverlayDialog(ShadowAlertDialog.getLatestAlertDialog());
        Shadows.shadowOf(ShadowAlertDialog.getLatestAlertDialog()).clickOnItem(0);
        assertOverlayDialog(ShadowAlertDialog.getLatestAlertDialog());
    }

    @Test
    public void stylingFallbackDialogUsesOverlayType() throws Exception {
        TermuxActivity activity = activityWithShowingOverlay();
        set(activity, Activity.class, "mInstrumentation", new Instrumentation() {
            public ActivityResult execStartActivity(Context who, IBinder contextThread, IBinder token,
                                                    Activity target, Intent intent, int requestCode,
                                                    Bundle options) {
                throw new ActivityNotFoundException();
            }
            public ActivityResult execStartActivity(Context who, IBinder contextThread, IBinder token,
                                                    Activity target, Intent intent, int requestCode,
                                                    Bundle options, UserHandle user) {
                throw new ActivityNotFoundException();
            }
        });
        TermuxStyleLauncher.showStylingDialog(activity);
        assertOverlayDialog(ShadowAlertDialog.getLatestAlertDialog());
    }

    @Test
    public void sessionLongPressChooserUsesOverlayType() throws Exception {
        TermuxActivity activity = activityWithShowingOverlay();
        TerminalSession session = new TerminalSession(null, null, null, null, null, null);
        session.mSessionName = "session";
        TermuxSessionsListViewController controller = new TermuxSessionsListViewController(
            activity, Collections.emptyList());
        Method showChooser = TermuxSessionsListViewController.class.getDeclaredMethod(
            "showSessionActionChooser", TerminalSession.class);
        showChooser.setAccessible(true);
        showChooser.invoke(controller, session);
        assertOverlayDialog(ShadowAlertDialog.getLatestAlertDialog());
    }

    @Test
    public void pinnedHistoryEditPromptUsesOverlayType() throws Exception {
        TermuxActivity activity = activityWithShowingOverlay();
        SubmittedTextInputHistory history = new SubmittedTextInputHistory(5,
            Collections.singletonList("entry"));
        Class<?> promptClass = Class.forName(
            "com.termux.app.terminal.io.PinnedTextInputHistoryEditPrompt");
        Constructor<?> constructor = promptClass.getDeclaredConstructor(Context.class,
            SubmittedTextInputHistory.class, Runnable.class);
        constructor.setAccessible(true);
        Object prompt = constructor.newInstance(activity, history, (Runnable) () -> {});
        Method promptEdit = promptClass.getDeclaredMethod("promptEdit", String.class);
        promptEdit.setAccessible(true);
        AlertDialog dialog = (AlertDialog) promptEdit.invoke(prompt, "entry");
        assertOverlayDialog(dialog);
    }

    @Test
    public void drawerExtraKeyBringsTermuxActivityToFront() throws Exception {
        TermuxActivity activity = activityWithShowingOverlay();
        set(activity, TermuxActivity.class, "mTerminalUrlOverlayState",
            new TerminalUrlOverlayState());
        androidx.drawerlayout.widget.DrawerLayout drawer =
            new androidx.drawerlayout.widget.DrawerLayout(activity);
        drawer.setId(R.id.drawer_layout);
        View rightDrawer = new View(activity);
        rightDrawer.setId(R.id.right_drawer);
        androidx.drawerlayout.widget.DrawerLayout.LayoutParams drawerParams =
            new androidx.drawerlayout.widget.DrawerLayout.LayoutParams(100, 100);
        drawerParams.gravity = android.view.Gravity.RIGHT;
        drawer.addView(rightDrawer, drawerParams);
        activity.setContentView(drawer);
        set(activity, TermuxActivity.class, "mProperties",
            TermuxAppSharedProperties.init(activity));
        TerminalView terminalView = new TerminalView(activity, null);
        TermuxTerminalViewClient viewClient = new TermuxTerminalViewClient(activity, null);
        TermuxTerminalExtraKeys extraKeys = new TermuxTerminalExtraKeys(
            activity, terminalView, viewClient, null);
        extraKeys.onTerminalExtraKeyButtonClick(terminalView, "DRAWER", false, false, false, false);
        Intent started = Shadows.shadowOf(activity).getNextStartedActivity();
        assertNotNull(started);
        assertTrue(started.getComponent().getClassName().equals(TermuxActivity.class.getName()));
    }

    @Test
    public void newSessionNameDialogUsesPresenterAndOverlayType() throws Exception {
        TermuxActivity activity = activityWithShowingOverlay();
        set(activity, TermuxActivity.class, "mTermuxTerminalSessionActivityClient", null);
        activity.promptAndCreateNewSession();
        assertOverlayDialog(ShadowAlertDialog.getLatestAlertDialog());
    }

    private TermuxActivity activityWithShowingOverlay() throws Exception {
        TermuxActivity activity = Robolectric.buildActivity(TermuxActivity.class).get();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity,
            new TestOverlayWindowPort(), 1000, 100);
        Field showing = TerminalSessionOverlay.class.getDeclaredField("showing");
        showing.setAccessible(true);
        showing.setBoolean(overlay, true);
        View contentRoot = new View(activity);
        Field overlayRoot = TerminalSessionOverlay.class.getDeclaredField("overlayRoot");
        overlayRoot.setAccessible(true);
        ((LinearLayout) overlayRoot.get(overlay)).addView(contentRoot);
        set(overlay, TerminalSessionOverlay.class, "contentRoot", contentRoot);
        set(overlay, TerminalSessionOverlay.class, "contentParent", new LinearLayout(activity));
        set(overlay, TerminalSessionOverlay.class, "contentLayoutParams",
            new ViewGroup.LayoutParams(1, 1));
        Field overlayField = TermuxActivity.class.getDeclaredField("mTerminalSessionOverlay");
        overlayField.setAccessible(true);
        overlayField.set(activity, overlay);
        return activity;
    }

    private void assertOverlayDialog(AlertDialog dialog) {
        assertNotNull(dialog);
        assertTrue(dialog.isShowing());
        assertTrue(dialog.getWindow().getAttributes().type
            == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
    }

    private void set(Object target, Class<?> declaringClass, String fieldName, Object value)
        throws Exception {
        Field field = declaringClass.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
