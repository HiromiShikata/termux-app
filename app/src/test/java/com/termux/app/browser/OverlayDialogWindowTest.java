package com.termux.app.browser;

import android.app.Activity;
import android.app.Dialog;
import android.os.Build;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.webkit.JsResult;

import com.termux.app.TermuxActivity;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
public class OverlayDialogWindowTest {
    @Test
    public void appliesOverlayWindowTypeBeforeShowing() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Dialog dialog = new Dialog(activity);

        OverlayDialogWindow.apply(dialog, true);

        Assert.assertEquals(expectedOverlayType(), dialog.getWindow().getAttributes().type);
    }

    @Test
    public void preservesDefaultWindowTypeWhenOverlayIsHidden() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Dialog dialog = new Dialog(activity);
        int originalType = dialog.getWindow().getAttributes().type;

        OverlayDialogWindow.apply(dialog, false);

        Assert.assertEquals(originalType, dialog.getWindow().getAttributes().type);
    }

    @Test
    public void appliesOverlayWindowTypeForTerminalActivityWithVisibleSessionOverlay() {
        TermuxActivity activity = Robolectric.buildActivity(TermuxActivity.class).get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout contentRoot = new FrameLayout(activity);
        ViewForTest sessionView = new ViewForTest(activity);
        host.addView(contentRoot, new FrameLayout.LayoutParams(120, 500));
        contentRoot.addView(sessionView, new FrameLayout.LayoutParams(120, 80));
        overlay.show(contentRoot, null, null, null, sessionView, null, 500);
        ReflectionHelpers.setField(activity, "mTerminalSessionOverlay", overlay);

        Dialog dialog = new Dialog(activity);
        OverlayDialogWindow.show(activity, dialog);

        Assert.assertEquals(expectedOverlayType(), dialog.getWindow().getAttributes().type);
    }

    @Test
    public void browserJavaScriptDialogUsesOverlayWindowWhenTerminalOverlayIsVisible() {
        TermuxActivity activity = Robolectric.buildActivity(TermuxActivity.class).get();
        TestOverlayWindowPort windowPort = new TestOverlayWindowPort();
        TerminalSessionOverlay overlay = new TerminalSessionOverlay(activity, windowPort, 1000, 100);
        FrameLayout host = new FrameLayout(activity);
        FrameLayout contentRoot = new FrameLayout(activity);
        ViewForTest sessionView = new ViewForTest(activity);
        host.addView(contentRoot, new FrameLayout.LayoutParams(120, 500));
        contentRoot.addView(sessionView, new FrameLayout.LayoutParams(120, 80));
        overlay.show(contentRoot, null, null, null, sessionView, null, 500);
        ReflectionHelpers.setField(activity, "mTerminalSessionOverlay", overlay);

        BrowserJsDialog.showAlert(activity, "Alert", ReflectionHelpers.callConstructor(JsResult.class));

        Assert.assertEquals(expectedOverlayType(),
            org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()
                .getWindow().getAttributes().type);
    }

    @Test
    @Config(sdk = 25)
    public void usesPhoneTypeBelowApplicationOverlayApiLevel() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Dialog dialog = new Dialog(activity);

        OverlayDialogWindow.apply(dialog, true);

        Assert.assertEquals(WindowManager.LayoutParams.TYPE_PHONE,
            dialog.getWindow().getAttributes().type);
    }

    private static int expectedOverlayType() {
        return Build.VERSION.SDK_INT >= 26
            ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            : WindowManager.LayoutParams.TYPE_PHONE;
    }

    private static final class ViewForTest extends android.view.View {
        ViewForTest(Activity activity) {
            super(activity);
        }
    }
}
