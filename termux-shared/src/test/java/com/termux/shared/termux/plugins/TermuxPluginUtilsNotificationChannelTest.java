package com.termux.shared.termux.plugins;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;

import com.termux.shared.termux.TermuxConstants;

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
}
