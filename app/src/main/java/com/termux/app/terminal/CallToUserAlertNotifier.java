package com.termux.app.terminal;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.service.notification.StatusBarNotification;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.shared.logger.Logger;
import com.termux.shared.notification.NotificationUtils;

import java.util.HashSet;
import java.util.Set;

public final class CallToUserAlertNotifier {
    private static final String LOG_TAG = "CallToUserAlertNotifier";

    static final String CHANNEL_ID = "termux_call_to_user_alert_channel_v2";
    private static final String REPLACED_CHANNEL_ID = "termux_call_to_user_alert_channel";
    static final int NOTIFICATION_ID = 1346;
    static final String EXTRA_CALL_TO_USER_SESSION_NAME = "com.termux.app.extra.CALL_TO_USER_SESSION_NAME";

    private static final String TAP_DATA_SCHEME = "termux-call-to-user";
    private static final String DISMISS_DATA_SCHEME = "termux-call-to-user-dismiss";
    static final String PREFERENCES_NAME = "call_to_user_alerts";
    private static final String PREFERENCES_KEY_ALERTED_IDENTITIES = "alerted_identities";
    private static final String PREFERENCES_KEY_SHOWN_SESSION_NAMES = "shown_session_names";
    private static final String PREFERENCES_KEY_ALERT_BODY_PREFIX = "alert_body_";
    private static final long[] VIBRATION_PATTERN_MILLIS = {0L, 250L, 250L, 250L};

    private CallToUserAlertNotifier() {
    }

    public static void setupChannel(@NonNull Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager notificationManager = notificationManager(context);
        if (notificationManager == null) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
            context.getString(R.string.call_to_user_alert_channel_name), NotificationManager.IMPORTANCE_HIGH);
        channel.enableVibration(true);
        channel.setVibrationPattern(VIBRATION_PATTERN_MILLIS);
        channel.setSound(NotificationUtils.getNotificationSoundUri(context),
            NotificationUtils.getNotificationSoundAttributes());
        notificationManager.createNotificationChannel(channel);
        notificationManager.deleteNotificationChannel(REPLACED_CHANNEL_ID);
    }

    @NonNull
    private static SharedPreferences preferences(@NonNull Context context) {
        return context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    @NonNull
    public static CallToUserAlertLedger.Storage ledgerStorage(@NonNull Context context) {
        SharedPreferences preferences = preferences(context);
        return new CallToUserAlertLedger.Storage() {
            @Override
            public String read() {
                return preferences.getString(PREFERENCES_KEY_ALERTED_IDENTITIES, null);
            }

            @Override
            public void write(@NonNull String value) {
                preferences.edit().putString(PREFERENCES_KEY_ALERTED_IDENTITIES, value).commit();
            }
        };
    }

    public static void postAlert(@NonNull Context context, @NonNull String sessionName, @NonNull String callText) {
        if (!canPostAlerts(context, sessionName)) return;
        NotificationManager notificationManager = notificationManager(context);
        if (notificationManager == null) return;
        notificationManager.notify(CallToUserNotificationTags.tagFor(sessionName), NOTIFICATION_ID,
            buildAlert(context, sessionName, callText, false));
        Set<String> shownSessionNames = readShownSessionNames(context);
        shownSessionNames.add(sessionName);
        writeShownSessionNames(context, shownSessionNames);
        writeAlertBody(context, sessionName, callText);
    }

    @NonNull
    public static Set<String> shownSessionNames(@NonNull Context context) {
        return readShownSessionNames(context);
    }

    public static void updateAlertBody(@NonNull Context context, @NonNull String sessionName,
                                       @NonNull String callBody) {
        if (!canPostAlerts(context, sessionName)) return;
        NotificationManager notificationManager = notificationManager(context);
        if (notificationManager == null || !isAlertActive(notificationManager, sessionName)) return;
        notificationManager.notify(CallToUserNotificationTags.tagFor(sessionName), NOTIFICATION_ID,
            buildAlert(context, sessionName, callBody, true));
        writeAlertBody(context, sessionName, callBody);
    }

    private static boolean isAlertActive(@NonNull NotificationManager notificationManager,
                                         @NonNull String sessionName) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return false;
        String tag = CallToUserNotificationTags.tagFor(sessionName);
        for (StatusBarNotification active : notificationManager.getActiveNotifications()) {
            if (active.getId() == NOTIFICATION_ID && tag.equals(active.getTag())) return true;
        }
        return false;
    }

    private static boolean canPostAlerts(@NonNull Context context, @NonNull String sessionName) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
            Logger.logWarn(LOG_TAG, "Skipping the call alert for session \"" + sessionName
                + "\": the POST_NOTIFICATIONS permission is not granted");
            return false;
        }
        return true;
    }

    @NonNull
    private static Notification buildAlert(@NonNull Context context, @NonNull String sessionName,
                                           @NonNull String text, boolean onlyAlertOnce) {
        PendingIntent tapIntent = PendingIntent.getActivity(context, 0,
            buildTapIntent(context, sessionName), pendingIntentFlags());
        PendingIntent dismissIntent = PendingIntent.getBroadcast(context, 0,
            buildDismissIntent(context, sessionName), pendingIntentFlags());
        return new NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_service_notification)
            .setContentTitle(sessionName)
            .setContentText(text)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setSound(NotificationUtils.getNotificationSoundUri(context))
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE)
            .setOnlyAlertOnce(onlyAlertOnce)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(tapIntent)
            .setDeleteIntent(dismissIntent)
            .build();
    }

    public static void cancelAlertsNotPending(@NonNull Context context, @NonNull Set<String> pendingSessionNames) {
        NotificationManager notificationManager = notificationManager(context);
        if (notificationManager == null) return;
        Set<String> knownSessionNames = readShownSessionNames(context);
        knownSessionNames.addAll(activeAlertSessionNames(notificationManager));
        Set<String> sessionNamesToCancel =
            CallToUserAlertCancellation.sessionsToCancel(knownSessionNames, pendingSessionNames);
        SharedPreferences.Editor editor = preferences(context).edit();
        for (String sessionName : sessionNamesToCancel) {
            notificationManager.cancel(CallToUserNotificationTags.tagFor(sessionName), NOTIFICATION_ID);
            knownSessionNames.remove(sessionName);
            editor.remove(alertBodyKey(sessionName));
        }
        editor.commit();
        writeShownSessionNames(context, knownSessionNames);
    }

    /**
     * Posts the stored body of a still-pending alert again, silently, after the owner dismissed it. Does nothing
     * when no session name is given or when no body is stored for the session (the alert was answered or
     * cancelled).
     */
    public static void repostIfStillPending(@NonNull Context context, @Nullable String sessionName) {
        if (sessionName == null || sessionName.isEmpty()) return;
        String storedBody = preferences(context).getString(alertBodyKey(sessionName), null);
        if (storedBody == null) {
            Logger.logWarn(LOG_TAG, "The call alert of session \"" + sessionName
                + "\" was dismissed but no body is stored, so it is not shown again");
            return;
        }
        if (!canPostAlerts(context, sessionName)) return;
        NotificationManager notificationManager = notificationManager(context);
        if (notificationManager == null) return;
        notificationManager.notify(CallToUserNotificationTags.tagFor(sessionName), NOTIFICATION_ID,
            buildAlert(context, sessionName, storedBody, true));
    }

    @NonNull
    private static String alertBodyKey(@NonNull String sessionName) {
        return PREFERENCES_KEY_ALERT_BODY_PREFIX + sessionName;
    }

    private static void writeAlertBody(@NonNull Context context, @NonNull String sessionName,
                                       @NonNull String body) {
        preferences(context).edit().putString(alertBodyKey(sessionName), body).commit();
    }

    @NonNull
    private static Set<String> activeAlertSessionNames(@NonNull NotificationManager notificationManager) {
        Set<String> sessionNames = new HashSet<>();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return sessionNames;
        for (StatusBarNotification active : notificationManager.getActiveNotifications()) {
            String sessionName = CallToUserNotificationTags.sessionNameFromTag(active.getTag());
            if (sessionName != null && active.getId() == NOTIFICATION_ID) {
                sessionNames.add(sessionName);
            }
        }
        return sessionNames;
    }

    @NonNull
    private static Set<String> readShownSessionNames(@NonNull Context context) {
        Set<String> stored = preferences(context).getStringSet(PREFERENCES_KEY_SHOWN_SESSION_NAMES, null);
        return stored == null ? new HashSet<>() : new HashSet<>(stored);
    }

    private static void writeShownSessionNames(@NonNull Context context, @NonNull Set<String> sessionNames) {
        preferences(context).edit().putStringSet(PREFERENCES_KEY_SHOWN_SESSION_NAMES, new HashSet<>(sessionNames))
            .commit();
    }

    @Nullable
    public static String sessionNameFromTapIntent(@Nullable Intent intent) {
        if (intent == null) return null;
        return intent.getStringExtra(EXTRA_CALL_TO_USER_SESSION_NAME);
    }

    @NonNull
    static Intent buildTapIntent(@NonNull Context context, @NonNull String sessionName) {
        Intent intent = new Intent(context, TermuxActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra(EXTRA_CALL_TO_USER_SESSION_NAME, sessionName);
        intent.setData(Uri.parse(TAP_DATA_SCHEME + "://session/" + Uri.encode(sessionName)));
        return intent;
    }

    @NonNull
    static Intent buildDismissIntent(@NonNull Context context, @NonNull String sessionName) {
        Intent intent = new Intent(context, CallToUserAlertDismissReceiver.class);
        intent.putExtra(EXTRA_CALL_TO_USER_SESSION_NAME, sessionName);
        // Per-session data keeps the PendingIntent of each session distinct: PendingIntent equality ignores extras.
        intent.setData(Uri.parse(DISMISS_DATA_SCHEME + "://session/" + Uri.encode(sessionName)));
        return intent;
    }

    private static int pendingIntentFlags() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return flags;
    }

    @Nullable
    private static NotificationManager notificationManager(@NonNull Context context) {
        return (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    }
}
