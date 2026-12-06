package com.termux.app.apkupdate;

import android.content.SharedPreferences;

public final class ApkUpdateDailyNotificationGate {

    public static final String KEY_LAST_NOTIFIED_UTC_DAY = "daily_update_notification_last_utc_day";

    private static final long NEVER_NOTIFIED = Long.MIN_VALUE;

    private final SharedPreferences preferences;

    public ApkUpdateDailyNotificationGate(SharedPreferences preferences) {
        this.preferences = preferences;
    }

    public boolean hasNotifiedOnUtcDayOf(long nowEpochMillis) {
        return preferences.getLong(KEY_LAST_NOTIFIED_UTC_DAY, NEVER_NOTIFIED) == utcDayOf(nowEpochMillis);
    }

    public void recordNotified(long nowEpochMillis) {
        preferences.edit().putLong(KEY_LAST_NOTIFIED_UTC_DAY, utcDayOf(nowEpochMillis)).apply();
    }

    private static long utcDayOf(long epochMillis) {
        return Math.floorDiv(epochMillis, ApkUpdateDailyCheckSchedule.ONE_DAY_MILLIS);
    }
}
