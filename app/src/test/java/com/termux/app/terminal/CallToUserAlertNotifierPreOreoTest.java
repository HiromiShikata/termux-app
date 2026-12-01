package com.termux.app.terminal;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.shadows.ShadowNotificationManager;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 25)
public class CallToUserAlertNotifierPreOreoTest {

    private static final String SESSION_NAME = "worker";
    private static final String BUNDLED_CHIME_URI =
        "android.resource://com.termux/raw/termux_notification_chime";

    private Context mContext;
    private ShadowNotificationManager mNotifications;

    @Before
    public void setUp() {
        mContext = RuntimeEnvironment.getApplication();
        ShadowApplication.getInstance().grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        mNotifications = Shadows.shadowOf((NotificationManager) mContext.getSystemService(Context.NOTIFICATION_SERVICE));
    }

    @Test
    public void alertNotificationPlaysTheBundledChimeOnPreOreoDevices() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, "🔴");

        Assert.assertEquals(1, mNotifications.getAllNotifications().size());
        Notification notification = mNotifications.getAllNotifications().get(0);
        Assert.assertEquals(BUNDLED_CHIME_URI, notification.sound.toString());
        Assert.assertEquals(0, notification.defaults & Notification.DEFAULT_SOUND);
    }
}
