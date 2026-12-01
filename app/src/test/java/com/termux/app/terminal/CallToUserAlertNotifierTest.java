package com.termux.app.terminal;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;

import com.termux.R;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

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
@Config(sdk = 33)
public class CallToUserAlertNotifierTest {

    private static final String SESSION_NAME = "worker";
    private static final String BODY = "Please review the plan.";
    private static final String LEGACY_CHANNEL_ID = "termux_call_to_user_alert_channel";
    private static final String BUNDLED_CHIME_URI =
        "android.resource://com.termux/raw/termux_notification_chime";

    private Context mContext;
    private ShadowNotificationManager mNotifications;

    @Before
    public void setUp() {
        mContext = RuntimeEnvironment.getApplication();
        ShadowApplication.getInstance().grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        CallToUserAlertNotifier.setupChannel(mContext);
        mNotifications = Shadows.shadowOf((NotificationManager) mContext.getSystemService(Context.NOTIFICATION_SERVICE));
    }

    @Test
    public void postedAlertIsNotCancelledByTappingIt() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, "🔴");

        Notification notification = alertNotification();
        Assert.assertEquals(0, notification.flags & Notification.FLAG_AUTO_CANCEL);
    }

    @Test
    public void bodyUpdateReplacesTheAlertTextInPlaceWithoutSoundingAgain() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, "🔴");

        CallToUserAlertNotifier.updateAlertBody(mContext, SESSION_NAME, BODY);

        Notification notification = alertNotification();
        Assert.assertEquals(BODY, notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
        Assert.assertNotEquals(0, notification.flags & Notification.FLAG_ONLY_ALERT_ONCE);
        Assert.assertEquals(0, notification.flags & Notification.FLAG_AUTO_CANCEL);
        Assert.assertEquals(1, mNotifications.getAllNotifications().size());
    }

    @Test
    public void bodyUpdateDoesNotReplaceAnAlertTheOwnerSwipedAway() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, "🔴");
        ((NotificationManager) mContext.getSystemService(Context.NOTIFICATION_SERVICE))
            .cancel(CallToUserNotificationTags.tagFor(SESSION_NAME), CallToUserAlertNotifier.NOTIFICATION_ID);

        CallToUserAlertNotifier.updateAlertBody(mContext, SESSION_NAME, BODY);

        Assert.assertEquals(0, mNotifications.getAllNotifications().size());
    }

    @Test
    public void bodyUpdateIsIgnoredWhenNoAlertIsShownForTheSession() {
        CallToUserAlertNotifier.updateAlertBody(mContext, SESSION_NAME, BODY);

        Assert.assertEquals(0, mNotifications.getAllNotifications().size());
    }

    @Test
    public void alertChannelPlaysTheBundledChimeAndRemovesTheLegacyChannel() {
        NotificationManager manager = (NotificationManager) mContext.getSystemService(Context.NOTIFICATION_SERVICE);
        manager.createNotificationChannel(new NotificationChannel(LEGACY_CHANNEL_ID, "legacy",
            NotificationManager.IMPORTANCE_HIGH));

        CallToUserAlertNotifier.setupChannel(mContext);

        NotificationChannel channel = manager.getNotificationChannel(CallToUserAlertNotifier.CHANNEL_ID);
        Assert.assertEquals(BUNDLED_CHIME_URI, channel.getSound().toString());
        Assert.assertEquals(AudioAttributes.USAGE_NOTIFICATION, channel.getAudioAttributes().getUsage());
        Assert.assertNull(manager.getNotificationChannel(LEGACY_CHANNEL_ID));
    }

    @Test
    public void bundledChimeIsAnOggVorbisFileInTheAppResources() throws IOException {
        byte[] header = new byte[4];
        try (InputStream chime = mContext.getResources().openRawResource(R.raw.termux_notification_chime)) {
            Assert.assertEquals(header.length, chime.read(header));
        }
        Assert.assertEquals("OggS", new String(header, StandardCharsets.US_ASCII));
    }

    @Test
    public void alertNotificationDoesNotRequestTheDefaultSound() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, "🔴");

        Notification notification = alertNotification();
        Assert.assertEquals(0, notification.defaults & Notification.DEFAULT_SOUND);
    }

    private Notification alertNotification() {
        Assert.assertEquals(1, mNotifications.getAllNotifications().size());
        return mNotifications.getAllNotifications().get(0);
    }
}
