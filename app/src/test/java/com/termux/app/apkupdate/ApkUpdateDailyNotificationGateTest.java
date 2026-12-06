package com.termux.app.apkupdate;

import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public class ApkUpdateDailyNotificationGateTest {

    private static final long DAY = 86_400_000L;
    private static final long DAY_START = 1_704_067_200_000L;

    private SharedPreferences newPreferences() {
        SharedPreferences preferences =
            PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        preferences.edit().clear().commit();
        return preferences;
    }

    @Test
    public void reportsNotNotifiedInitially() {
        ApkUpdateDailyNotificationGate gate = new ApkUpdateDailyNotificationGate(newPreferences());

        Assert.assertFalse(gate.hasNotifiedOnUtcDayOf(DAY_START));
        Assert.assertFalse(gate.hasNotifiedOnUtcDayOf(0L));
    }

    @Test
    public void reportsNotifiedForEveryInstantOfTheSameUtcDay() {
        ApkUpdateDailyNotificationGate gate = new ApkUpdateDailyNotificationGate(newPreferences());
        gate.recordNotified(DAY_START + 11 * 3_600_000L);

        long[] sameDay = {DAY_START, DAY_START + 1, DAY_START + 11 * 3_600_000L, DAY_START + DAY - 1000L,
            DAY_START + DAY - 1L};
        for (long instant : sameDay) {
            Assert.assertTrue("instant " + instant, gate.hasNotifiedOnUtcDayOf(instant));
        }
    }

    @Test
    public void reportsNotNotifiedOnAdjacentUtcDays() {
        ApkUpdateDailyNotificationGate gate = new ApkUpdateDailyNotificationGate(newPreferences());
        gate.recordNotified(DAY_START + 11 * 3_600_000L);

        Assert.assertFalse(gate.hasNotifiedOnUtcDayOf(DAY_START + DAY));
        Assert.assertFalse(gate.hasNotifiedOnUtcDayOf(DAY_START + 2 * DAY));
        Assert.assertFalse(gate.hasNotifiedOnUtcDayOf(DAY_START - 1L));
        Assert.assertFalse(gate.hasNotifiedOnUtcDayOf(DAY_START - DAY));
    }

    @Test
    public void midnightBoundaryRecordedAt235959BelongsToThatDayOnly() {
        ApkUpdateDailyNotificationGate gate = new ApkUpdateDailyNotificationGate(newPreferences());
        long lastSecond = DAY_START + DAY - 1000L;
        long nextMidnight = DAY_START + DAY;
        gate.recordNotified(lastSecond);

        Assert.assertTrue(gate.hasNotifiedOnUtcDayOf(lastSecond));
        Assert.assertFalse(gate.hasNotifiedOnUtcDayOf(nextMidnight));
    }

    @Test
    public void recordAtMidnightStartsTheNewDayOnly() {
        ApkUpdateDailyNotificationGate gate = new ApkUpdateDailyNotificationGate(newPreferences());
        gate.recordNotified(DAY_START + DAY);

        Assert.assertTrue(gate.hasNotifiedOnUtcDayOf(DAY_START + DAY));
        Assert.assertFalse(gate.hasNotifiedOnUtcDayOf(DAY_START + DAY - 1000L));
    }

    @Test
    public void recordPersistsAcrossGateInstances() {
        SharedPreferences preferences = newPreferences();
        new ApkUpdateDailyNotificationGate(preferences).recordNotified(DAY_START + 5L);

        Assert.assertTrue(new ApkUpdateDailyNotificationGate(preferences).hasNotifiedOnUtcDayOf(DAY_START + 9L));
    }

    @Test
    public void failedCheckThenRetryNotifiesAtMostOncePerDay() {
        ApkUpdateDailyNotificationGate gate = new ApkUpdateDailyNotificationGate(newPreferences());
        long failedCheckTime = DAY_START + 11 * 3_600_000L;
        long retryTime = failedCheckTime + 30 * 60_000L;
        long secondRetryTime = retryTime + 30 * 60_000L;
        int notifications = 0;

        Assert.assertFalse(gate.hasNotifiedOnUtcDayOf(failedCheckTime));

        if (!gate.hasNotifiedOnUtcDayOf(retryTime)) {
            notifications++;
            gate.recordNotified(retryTime);
        }
        if (!gate.hasNotifiedOnUtcDayOf(secondRetryTime)) {
            notifications++;
            gate.recordNotified(secondRetryTime);
        }

        Assert.assertEquals(1, notifications);
    }

    @Test
    public void newDayAllowsOneMoreNotification() {
        ApkUpdateDailyNotificationGate gate = new ApkUpdateDailyNotificationGate(newPreferences());
        int notifications = 0;

        for (int day = 0; day < 3; day++) {
            for (int attempt = 0; attempt < 3; attempt++) {
                long now = DAY_START + day * DAY + 11 * 3_600_000L + attempt * 60_000L;
                if (!gate.hasNotifiedOnUtcDayOf(now)) {
                    notifications++;
                    gate.recordNotified(now);
                }
            }
        }

        Assert.assertEquals(3, notifications);
    }
}
