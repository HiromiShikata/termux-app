package com.termux.shared.termux.plugins;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;
import android.provider.Settings;

import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.notification.NotificationUtils;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.P)
public class TermuxPluginUtilsNotificationChannelTest {

    private static final String LEGACY_CHANNEL_ID = "termux_plugin_command_errors_notification_channel";

    @Test
    public void pluginErrorsChannelPlaysTheBundledChimeAndRemovesTheLegacyChannel() {
        Context context = RuntimeEnvironment.getApplication();
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        manager.createNotificationChannel(new NotificationChannel(LEGACY_CHANNEL_ID, "legacy",
            NotificationManager.IMPORTANCE_HIGH));

        TermuxPluginUtils.setupPluginCommandErrorsNotificationChannel(context);

        NotificationChannel channel = manager.getNotificationChannel(
            TermuxConstants.TERMUX_PLUGIN_COMMAND_ERRORS_NOTIFICATION_CHANNEL_ID);
        Assert.assertEquals("android.resource://" + context.getPackageName() + "/raw/termux_notification_chime",
            channel.getSound().toString());
        Assert.assertEquals(AudioAttributes.USAGE_NOTIFICATION, channel.getAudioAttributes().getUsage());
        Assert.assertNull(manager.getNotificationChannel(LEGACY_CHANNEL_ID));
    }

    @Test
    public void channelMigrationPreservesUserSettings() {
        Context context = RuntimeEnvironment.getApplication();
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel legacy = new NotificationChannel(LEGACY_CHANNEL_ID, "legacy",
            NotificationManager.IMPORTANCE_NONE);
        legacy.enableVibration(true);
        legacy.setVibrationPattern(new long[]{1L, 2L});
        legacy.enableLights(true);
        legacy.setBypassDnd(true);
        legacy.setLockscreenVisibility(android.app.Notification.VISIBILITY_SECRET);
        legacy.setShowBadge(false);
        manager.createNotificationChannel(legacy);

        NotificationUtils.setupNotificationChannelWithSound(context, "new-channel", "new",
            NotificationManager.IMPORTANCE_HIGH, LEGACY_CHANNEL_ID);

        NotificationChannel migrated = manager.getNotificationChannel("new-channel");
        Assert.assertEquals(NotificationManager.IMPORTANCE_NONE, migrated.getImportance());
        Assert.assertTrue(migrated.shouldVibrate());
        Assert.assertArrayEquals(new long[]{1L, 2L}, migrated.getVibrationPattern());
        Assert.assertTrue(migrated.shouldShowLights());
        Assert.assertTrue(migrated.canBypassDnd());
        Assert.assertEquals(android.app.Notification.VISIBILITY_SECRET, migrated.getLockscreenVisibility());
        Assert.assertFalse(migrated.canShowBadge());
        Assert.assertNull(manager.getNotificationChannel(LEGACY_CHANNEL_ID));
    }

    @Test
    public void channelMigrationPreservesCustomSoundAndAudioAttributes() {
        Context context = RuntimeEnvironment.getApplication();
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel legacy = new NotificationChannel(LEGACY_CHANNEL_ID, "legacy",
            NotificationManager.IMPORTANCE_HIGH);
        android.net.Uri customSound = android.net.Uri.parse("content://custom-sound");
        AudioAttributes customAttributes = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .build();
        legacy.setSound(customSound, customAttributes);
        manager.createNotificationChannel(legacy);

        NotificationUtils.setupNotificationChannelWithSound(context, "new-channel", "new",
            NotificationManager.IMPORTANCE_HIGH, LEGACY_CHANNEL_ID);

        NotificationChannel migrated = manager.getNotificationChannel("new-channel");
        Assert.assertEquals(customSound, migrated.getSound());
        Assert.assertEquals(customAttributes, migrated.getAudioAttributes());
    }

    @Test
    public void channelMigrationPreservesSilencedSound() {
        Context context = RuntimeEnvironment.getApplication();
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel legacy = new NotificationChannel(LEGACY_CHANNEL_ID, "legacy",
            NotificationManager.IMPORTANCE_HIGH);
        legacy.setSound(null, null);
        manager.createNotificationChannel(legacy);

        NotificationUtils.setupNotificationChannelWithSound(context, "new-channel", "new",
            NotificationManager.IMPORTANCE_HIGH, LEGACY_CHANNEL_ID);

        Assert.assertNull(manager.getNotificationChannel("new-channel").getSound());
    }

    @Test
    public void channelMigrationUsesBundledSoundWhenSoundIsTheSystemDefault() {
        Context context = RuntimeEnvironment.getApplication();
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel legacy = new NotificationChannel(LEGACY_CHANNEL_ID, "legacy",
            NotificationManager.IMPORTANCE_HIGH);
        legacy.setSound(Settings.System.DEFAULT_NOTIFICATION_URI,
            new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
        manager.createNotificationChannel(legacy);

        NotificationUtils.setupNotificationChannelWithSound(context, "new-channel", "new",
            NotificationManager.IMPORTANCE_HIGH, LEGACY_CHANNEL_ID);

        Assert.assertEquals(NotificationUtils.getNotificationSoundUri(context),
            manager.getNotificationChannel("new-channel").getSound());
    }

    @Test
    @Config(sdk = Build.VERSION_CODES.N)
    public void pluginErrorNotificationUsesBundledSoundBeforeOreo() {
        Context context = RuntimeEnvironment.getApplication();
        android.app.Notification notification = TermuxPluginUtils
            .getPluginCommandErrorsNotificationBuilder(context, context, "title", "text", "text", null, null,
                com.termux.shared.notification.NotificationUtils.NOTIFICATION_MODE_VIBRATE).build();

        Assert.assertEquals(NotificationUtils.getNotificationSoundUri(context), notification.sound);
    }
}
