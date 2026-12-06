package com.termux.app.apkupdate;

import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public class ApkUpdateDailyCheckTimeSettingsTest {

    private SharedPreferences newPreferences() {
        SharedPreferences preferences =
            PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        preferences.edit().clear().commit();
        return preferences;
    }

    @Test
    public void defaultsToElevenUtcWhenNeverSet() {
        ApkUpdateDailyCheckTimeSettings settings = new ApkUpdateDailyCheckTimeSettings(newPreferences());

        Assert.assertEquals(660, ApkUpdateDailyCheckTimeSettings.DEFAULT_MINUTE_OF_DAY_UTC);
        Assert.assertEquals(660, settings.getMinuteOfDayUtc());
    }

    @Test
    public void keyIsStable() {
        Assert.assertEquals("daily_update_check_minute_of_day_utc",
            ApkUpdateDailyCheckTimeSettings.KEY_MINUTE_OF_DAY_UTC);
    }

    @Test
    public void persistsAcceptedValuesAcrossInstances() {
        SharedPreferences preferences = newPreferences();
        int[] minutes = {0, 1, 660, 1000, 1439};

        for (int minute : minutes) {
            new ApkUpdateDailyCheckTimeSettings(preferences).setMinuteOfDayUtc(minute);

            Assert.assertEquals(minute, new ApkUpdateDailyCheckTimeSettings(preferences).getMinuteOfDayUtc());
            Assert.assertEquals(minute,
                preferences.getInt(ApkUpdateDailyCheckTimeSettings.KEY_MINUTE_OF_DAY_UTC, -1));
        }
    }

    @Test
    public void outOfRangeStoredValueYieldsDefault() {
        int[] storedValues = {-1, 1440, 5000, Integer.MIN_VALUE, Integer.MAX_VALUE};

        for (int stored : storedValues) {
            SharedPreferences preferences = newPreferences();
            preferences.edit().putInt(ApkUpdateDailyCheckTimeSettings.KEY_MINUTE_OF_DAY_UTC, stored).commit();

            Assert.assertEquals("stored " + stored, 660,
                new ApkUpdateDailyCheckTimeSettings(preferences).getMinuteOfDayUtc());
        }
    }

    @Test
    public void setRejectsOutOfRangeValuesAndKeepsPreviousValue() {
        int[] rejected = {-1, 1440, Integer.MIN_VALUE, Integer.MAX_VALUE};

        for (int minute : rejected) {
            SharedPreferences preferences = newPreferences();
            ApkUpdateDailyCheckTimeSettings settings = new ApkUpdateDailyCheckTimeSettings(preferences);
            settings.setMinuteOfDayUtc(300);

            try {
                settings.setMinuteOfDayUtc(minute);
                Assert.fail("expected IllegalArgumentException for " + minute);
            } catch (IllegalArgumentException expected) {
                Assert.assertEquals(300, settings.getMinuteOfDayUtc());
            }
        }
    }

    @Test
    public void formatsMinuteOfDayAsUtcClockTime() {
        Object[][] table = {
            {0, "00:00 UTC"},
            {5, "00:05 UTC"},
            {59, "00:59 UTC"},
            {60, "01:00 UTC"},
            {660, "11:00 UTC"},
            {785, "13:05 UTC"},
            {1380, "23:00 UTC"},
            {1439, "23:59 UTC"},
        };

        for (Object[] row : table) {
            Assert.assertEquals(row[1], ApkUpdateDailyCheckTimeSettings.format((Integer) row[0]));
        }
    }
}
