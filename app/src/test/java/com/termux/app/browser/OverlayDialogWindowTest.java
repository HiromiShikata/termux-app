package com.termux.app.browser;

import android.app.Activity;
import android.app.Dialog;
import android.os.Build;
import android.view.WindowManager;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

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
}
