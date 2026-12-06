package com.termux.app.apkupdate;

import android.content.SharedPreferences;

import java.util.Locale;

public final class ApkUpdateDailyCheckTimeSettings {

    public static final String KEY_MINUTE_OF_DAY_UTC = "daily_update_check_minute_of_day_utc";
    public static final int DEFAULT_MINUTE_OF_DAY_UTC = 660;

    private static final int MINUTES_PER_HOUR = 60;
    private static final int MINUTES_PER_DAY = 1440;

    private final SharedPreferences preferences;

    public ApkUpdateDailyCheckTimeSettings(SharedPreferences preferences) {
        this.preferences = preferences;
    }

    public int getMinuteOfDayUtc() {
        int stored = preferences.getInt(KEY_MINUTE_OF_DAY_UTC, DEFAULT_MINUTE_OF_DAY_UTC);
        return isValid(stored) ? stored : DEFAULT_MINUTE_OF_DAY_UTC;
    }

    public void setMinuteOfDayUtc(int minuteOfDayUtc) {
        if (!isValid(minuteOfDayUtc)) {
            throw new IllegalArgumentException("minuteOfDayUtc must be in 0..1439 but was " + minuteOfDayUtc);
        }
        preferences.edit().putInt(KEY_MINUTE_OF_DAY_UTC, minuteOfDayUtc).apply();
    }

    public static String format(int minuteOfDayUtc) {
        return String.format(Locale.ROOT, "%02d:%02d UTC",
            minuteOfDayUtc / MINUTES_PER_HOUR, minuteOfDayUtc % MINUTES_PER_HOUR);
    }

    private static boolean isValid(int minuteOfDayUtc) {
        return minuteOfDayUtc >= 0 && minuteOfDayUtc < MINUTES_PER_DAY;
    }
}
