package com.termux.app.terminal;

import static org.junit.Assert.assertEquals;

import com.termux.app.apkupdate.ApkUpdateNotifier;
import com.termux.shared.termux.TermuxConstants;

import org.junit.Test;

import java.lang.reflect.Field;

public class NotificationChannelIdsTest {

    @Test
    public void notificationSoundChannelIdsRemainStable() throws ReflectiveOperationException {
        String[][] channelIds = {
            {"termux_call_to_user_alert_channel_v2", CallToUserAlertNotifier.CHANNEL_ID},
            {"apk_update_available_v2", privateChannelId(ApkUpdateNotifier.class)},
            {"termux_crash_reports_notification_channel_v2",
                TermuxConstants.TERMUX_CRASH_REPORTS_NOTIFICATION_CHANNEL_ID},
            {"termux_plugin_command_errors_notification_channel_v2",
                TermuxConstants.TERMUX_PLUGIN_COMMAND_ERRORS_NOTIFICATION_CHANNEL_ID}
        };

        for (String[] channelId : channelIds) {
            assertEquals(channelId[0], channelId[1]);
        }
    }

    private static String privateChannelId(Class<?> notifierClass) throws ReflectiveOperationException {
        Field channelIdField = notifierClass.getDeclaredField("CHANNEL_ID");
        channelIdField.setAccessible(true);
        return (String) channelIdField.get(null);
    }
}
