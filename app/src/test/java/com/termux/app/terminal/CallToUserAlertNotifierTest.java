package com.termux.app.terminal;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;

import androidx.core.app.NotificationCompat;

import com.termux.R;
import com.termux.app.TermuxActivity;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;

import org.junit.Assert;
import org.junit.After;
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
        AppForegroundState.resetForTesting();
        mContext = RuntimeEnvironment.getApplication();
        ShadowApplication.getInstance().grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        CallToUserAlertNotifier.setupChannel(mContext);
        mNotifications = Shadows.shadowOf((NotificationManager) mContext.getSystemService(Context.NOTIFICATION_SERVICE));
    }

    @After
    public void tearDown() {
        AppForegroundState.resetForTesting();
    }

    @Test
    public void foregroundAlertIsPostedSilentlyWithItsBodyAndOngoingFlag() {
        AppForegroundState.onActivityStarted();

        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, BODY);

        Notification notification = alertNotification();
        Assert.assertEquals(BODY, notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
        Assert.assertNotEquals(0, notification.flags & Notification.FLAG_ONGOING_EVENT);
        Assert.assertNull(notification.sound);
        Assert.assertEquals(0, notification.defaults & Notification.DEFAULT_SOUND);
        Assert.assertEquals(0, notification.defaults & Notification.DEFAULT_VIBRATE);
        Assert.assertNull(notification.vibrate);
    }

    @Test
    public void foregroundAlertUsesSilentGroupAlertBehaviorAndOnlyAlertsOnce() {
        AppForegroundState.onActivityStarted();

        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, BODY);

        Notification notification = alertNotification();
        Assert.assertEquals("silent", notification.getGroup());
        Assert.assertEquals(NotificationCompat.GROUP_ALERT_SUMMARY,
            NotificationCompat.getGroupAlertBehavior(notification));
        Assert.assertNotEquals(0, notification.flags & Notification.FLAG_ONLY_ALERT_ONCE);
    }

    @Test
    public void backgroundAlertUsesTheConfiguredSoundAndVibration() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, BODY);

        Notification notification = alertNotification();
        Assert.assertNotNull(notification.sound);
        Assert.assertNotEquals(0, notification.defaults & Notification.DEFAULT_VIBRATE);
    }

    @Test
    public void backgroundAlertDoesNotUseSilentGroupAlertBehavior() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, BODY);

        Notification notification = alertNotification();
        Assert.assertNull(notification.getGroup());
        Assert.assertNotEquals(NotificationCompat.GROUP_ALERT_SUMMARY,
            NotificationCompat.getGroupAlertBehavior(notification));
    }

    @Test
    public void foregroundAlertRemainsPostedAfterLeavingForeground() {
        AppForegroundState.onActivityStarted();
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, BODY);
        AppForegroundState.onActivityStopped();

        Notification notification = alertNotification();
        Assert.assertEquals(BODY, notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
        Assert.assertNull(notification.sound);
        Assert.assertEquals(0, notification.defaults & Notification.DEFAULT_VIBRATE);
    }

    @Test
    public void foregroundAlertIsRemovedWhenTheReplyCancelsPendingAlerts() {
        AppForegroundState.onActivityStarted();
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, BODY);
        AppForegroundState.onActivityStopped();

        CallToUserAlertNotifier.cancelAlertsNotPending(mContext, Collections.<String>emptySet());

        Assert.assertEquals(0, mNotifications.getAllNotifications().size());
    }

    @Test
    public void postedAlertIsNotCancelledByTappingIt() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, "🔴");

        Notification notification = alertNotification();
        Assert.assertEquals(0, notification.flags & Notification.FLAG_AUTO_CANCEL);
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

    @Test
    public void postedAlertIsOngoingAndHasADeleteIntent() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, "🔴");

        Notification notification = alertNotification();
        Assert.assertNotNull(notification.deleteIntent);
        Assert.assertNotEquals(0, notification.flags & Notification.FLAG_ONGOING_EVENT);
        Assert.assertEquals(0, notification.flags & Notification.FLAG_AUTO_CANCEL);
    }

    @Test
    public void alertTapOpensTermuxActivityWithTheSessionName() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, "🔴");

        Intent tapIntent = Shadows.shadowOf(alertNotification().contentIntent).getSavedIntent();
        Assert.assertEquals(TermuxActivity.class.getName(), tapIntent.getComponent().getClassName());
        Assert.assertEquals(SESSION_NAME,
            tapIntent.getStringExtra(CallToUserAlertNotifier.EXTRA_CALL_TO_USER_SESSION_NAME));
    }

    @Test
    public void repostIfStillPendingPostsTheStoredBodyWithOnlyAlertOnce() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, BODY);
        dismissAlert(SESSION_NAME);

        CallToUserAlertNotifier.repostIfStillPending(mContext, SESSION_NAME);

        Notification reposted = mNotifications.getNotification(
            CallToUserNotificationTags.tagFor(SESSION_NAME), CallToUserAlertNotifier.NOTIFICATION_ID);
        Assert.assertNotNull(reposted);
        Assert.assertEquals(BODY, reposted.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
        Assert.assertNotEquals(0, reposted.flags & Notification.FLAG_ONLY_ALERT_ONCE);
        Assert.assertEquals(1, mNotifications.getAllNotifications().size());
    }

    @Test
    public void repostIfStillPendingPostsTheAlertWithoutSoundOrVibration() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, BODY);
        dismissAlert(SESSION_NAME);

        CallToUserAlertNotifier.repostIfStillPending(mContext, SESSION_NAME);

        Notification reposted = mNotifications.getNotification(
            CallToUserNotificationTags.tagFor(SESSION_NAME), CallToUserAlertNotifier.NOTIFICATION_ID);
        Assert.assertNotNull(reposted);
        Assert.assertNull(reposted.sound);
        Assert.assertEquals(0, reposted.defaults & Notification.DEFAULT_VIBRATE);
    }

    @Test
    public void repostIfStillPendingPostsNothingWhenNothingIsStoredForTheSession() {
        CallToUserAlertNotifier.repostIfStillPending(mContext, SESSION_NAME);

        Assert.assertEquals(0, mNotifications.getAllNotifications().size());
    }

    @Test
    public void repostIfStillPendingPostsNothingAfterTheReplyCancelsPendingAlerts() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, BODY);

        CallToUserAlertNotifier.cancelAlertsNotPending(mContext, Collections.<String>emptySet());
        CallToUserAlertNotifier.repostIfStillPending(mContext, SESSION_NAME);

        Assert.assertEquals(0, mNotifications.getAllNotifications().size());
    }

    @Test
    public void repostIfStillPendingPostsNothingForANullOrEmptySessionName() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, BODY);
        dismissAlert(SESSION_NAME);

        for (String sessionName : Arrays.asList(null, "")) {
            CallToUserAlertNotifier.repostIfStillPending(mContext, sessionName);
            Assert.assertEquals("session name: " + sessionName, 0, mNotifications.getAllNotifications().size());
        }
    }

    @Test
    public void dismissingThePendingAlertRepostsItThroughTheDismissReceiver() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, BODY);
        PendingIntent deleteIntent = alertNotification().deleteIntent;
        Assert.assertNotNull(deleteIntent);
        dismissAlert(SESSION_NAME);

        Intent receiverIntent = Shadows.shadowOf(deleteIntent).getSavedIntent();
        Assert.assertTrue(Shadows.shadowOf(deleteIntent).isBroadcastIntent());
        Assert.assertEquals(CallToUserAlertDismissReceiver.class.getName(),
            receiverIntent.getComponent().getClassName());
        new CallToUserAlertDismissReceiver().onReceive(mContext, receiverIntent);

        Notification reposted = mNotifications.getNotification(
            CallToUserNotificationTags.tagFor(SESSION_NAME), CallToUserAlertNotifier.NOTIFICATION_ID);
        Assert.assertNotNull(reposted);
        Assert.assertEquals(BODY, reposted.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
        Assert.assertNotEquals(0, reposted.flags & Notification.FLAG_ONLY_ALERT_ONCE);
    }

    @Test
    public void updateAlertBodyRepostsTheShownAlertAndSwipeRepostKeepsTheNewText() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, BODY);

        String updatedBody = "The complete call body.";
        Assert.assertTrue(CallToUserAlertNotifier.updateAlertBody(mContext, SESSION_NAME,
            updatedBody));

        Notification updated = mNotifications.getNotification(
            CallToUserNotificationTags.tagFor(SESSION_NAME), CallToUserAlertNotifier.NOTIFICATION_ID);
        Assert.assertNotNull(updated);
        Assert.assertEquals(updatedBody, updated.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
        Assert.assertEquals(updatedBody, updated.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString());
        Assert.assertNotEquals(0, updated.flags & Notification.FLAG_ONLY_ALERT_ONCE);
        Assert.assertNotEquals(0, updated.flags & Notification.FLAG_ONGOING_EVENT);
        Assert.assertNull(updated.sound);
        Assert.assertEquals(0, updated.defaults & Notification.DEFAULT_VIBRATE);

        dismissAlert(SESSION_NAME);
        CallToUserAlertNotifier.repostIfStillPending(mContext, SESSION_NAME);
        Notification reposted = mNotifications.getNotification(
            CallToUserNotificationTags.tagFor(SESSION_NAME), CallToUserAlertNotifier.NOTIFICATION_ID);
        Assert.assertEquals(updatedBody, reposted.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
        Assert.assertEquals(updatedBody, reposted.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString());
    }

    @Test
    public void updateAlertBodyReturnsFalseAndPostsNothingWhenTheAlertIsNotShown() {
        Assert.assertFalse(CallToUserAlertNotifier.updateAlertBody(mContext, SESSION_NAME, "new body"));
        Assert.assertEquals(0, mNotifications.getAllNotifications().size());

        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, BODY);
        CallToUserAlertNotifier.cancelAlertsNotPending(mContext, Collections.<String>emptySet());

        Assert.assertFalse(CallToUserAlertNotifier.updateAlertBody(mContext, SESSION_NAME, "new body"));
        Assert.assertEquals(0, mNotifications.getAllNotifications().size());
    }

    @Test
    public void dismissReceiverRepostsNothingWhenTheIntentCarriesNoSessionName() {
        CallToUserAlertNotifier.postAlert(mContext, SESSION_NAME, BODY);
        dismissAlert(SESSION_NAME);

        new CallToUserAlertDismissReceiver().onReceive(mContext, new Intent());
        new CallToUserAlertDismissReceiver().onReceive(mContext, null);

        Assert.assertEquals(0, mNotifications.getAllNotifications().size());
    }

    private void dismissAlert(String sessionName) {
        ((NotificationManager) mContext.getSystemService(Context.NOTIFICATION_SERVICE))
            .cancel(CallToUserNotificationTags.tagFor(sessionName), CallToUserAlertNotifier.NOTIFICATION_ID);
    }

    private Notification alertNotification() {
        Assert.assertEquals(1, mNotifications.getAllNotifications().size());
        return mNotifications.getAllNotifications().get(0);
    }
}
