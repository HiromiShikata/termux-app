package com.termux.app.apkupdate;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowApplication;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ApkUpdateNotifierChannelTest {

    private static final String LEGACY_CHANNEL_ID = "apk_update_available";
    private static final String CHANNEL_ID = "apk_update_available_v2";
    private static final String BUNDLED_CHIME_URI =
        "android.resource://com.termux/raw/termux_notification_chime";

    private Context mContext;
    private NotificationManager mManager;

    @Before
    public void setUp() {
        mContext = RuntimeEnvironment.getApplication();
        mManager = (NotificationManager) mContext.getSystemService(Context.NOTIFICATION_SERVICE);
        ShadowApplication.getInstance().grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
    }

    @Test
    public void updateChannelPlaysTheBundledChimeAndRemovesTheLegacyChannel() {
        mManager.createNotificationChannel(new NotificationChannel(LEGACY_CHANNEL_ID, "legacy",
            NotificationManager.IMPORTANCE_DEFAULT));

        ApkUpdateNotifier.notify(mContext, ApkUpdateAvailability.available("1.2.3",
            "https://example.invalid/termux.apk", "termux.apk"));

        NotificationChannel channel = mManager.getNotificationChannel(CHANNEL_ID);
        Assert.assertEquals(BUNDLED_CHIME_URI, channel.getSound().toString());
        Assert.assertEquals(AudioAttributes.USAGE_NOTIFICATION, channel.getAudioAttributes().getUsage());
        Assert.assertNull(mManager.getNotificationChannel(LEGACY_CHANNEL_ID));
    }
}
