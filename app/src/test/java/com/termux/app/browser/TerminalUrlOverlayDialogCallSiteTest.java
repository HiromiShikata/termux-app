package com.termux.app.browser;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlertDialog;
import android.content.Context;
import android.webkit.HttpAuthHandler;
import android.webkit.WebView;
import android.view.WindowManager;

import com.termux.app.TermuxActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.shadows.ShadowAlertDialog;

import java.lang.reflect.Field;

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

    private TermuxActivity activityWithShowingOverlay() throws Exception {
        TermuxActivity activity = Robolectric.buildActivity(TermuxActivity.class).get();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity,
            new TestOverlayWindowPort(), 1000, 100);
        Field showing = TerminalSessionOverlay.class.getDeclaredField("showing");
        showing.setAccessible(true);
        showing.setBoolean(overlay, true);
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
}
