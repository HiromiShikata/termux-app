package com.termux.app.apkupdate;

import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public class ApkUpdateDailyNotificationDispatcherTest {

    private static final long DAY = 86_400_000L;
    private static final long DAY_START = 1_704_067_200_000L;

    private SharedPreferences newPreferences() {
        SharedPreferences preferences =
            PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication());
        preferences.edit().clear().commit();
        return preferences;
    }

    private static final class CountingNotification implements Runnable {
        int runCount;

        @Override
        public void run() {
            runCount++;
        }
    }

    @Test
    public void firstDispatchRunsNotificationAndReturnsTrue() {
        ApkUpdateDailyNotificationDispatcher dispatcher =
            new ApkUpdateDailyNotificationDispatcher(new ApkUpdateDailyNotificationGate(newPreferences()));
        CountingNotification notification = new CountingNotification();

        Assert.assertTrue(dispatcher.dispatchIfNotYetNotified(DAY_START + 11 * 3_600_000L, notification));
        Assert.assertEquals(1, notification.runCount);
    }

    @Test
    public void secondDispatchOnSameUtcDayDoesNotRunNotificationAndReturnsFalse() {
        ApkUpdateDailyNotificationDispatcher dispatcher =
            new ApkUpdateDailyNotificationDispatcher(new ApkUpdateDailyNotificationGate(newPreferences()));
        CountingNotification notification = new CountingNotification();
        long[] sameDayInstants = {DAY_START + 11 * 3_600_000L, DAY_START + 11 * 3_600_000L + 60_000L,
            DAY_START + DAY - 1L, DAY_START};

        Assert.assertTrue(dispatcher.dispatchIfNotYetNotified(sameDayInstants[0], notification));
        for (int index = 1; index < sameDayInstants.length; index++) {
            Assert.assertFalse("instant " + sameDayInstants[index],
                dispatcher.dispatchIfNotYetNotified(sameDayInstants[index], notification));
        }

        Assert.assertEquals(1, notification.runCount);
    }

    @Test
    public void nextUtcDayAllowsOneMoreNotification() {
        ApkUpdateDailyNotificationDispatcher dispatcher =
            new ApkUpdateDailyNotificationDispatcher(new ApkUpdateDailyNotificationGate(newPreferences()));
        CountingNotification notification = new CountingNotification();

        for (int day = 0; day < 3; day++) {
            long now = DAY_START + day * DAY + 11 * 3_600_000L;
            Assert.assertTrue(dispatcher.dispatchIfNotYetNotified(now, notification));
            Assert.assertFalse(dispatcher.dispatchIfNotYetNotified(now + 1000L, notification));
        }

        Assert.assertEquals(3, notification.runCount);
    }

    @Test
    public void midnightBoundaryBetween235959And000000SeparatesDays() {
        ApkUpdateDailyNotificationDispatcher dispatcher =
            new ApkUpdateDailyNotificationDispatcher(new ApkUpdateDailyNotificationGate(newPreferences()));
        CountingNotification notification = new CountingNotification();

        Assert.assertTrue(dispatcher.dispatchIfNotYetNotified(DAY_START + DAY - 1000L, notification));
        Assert.assertFalse(dispatcher.dispatchIfNotYetNotified(DAY_START + DAY - 1L, notification));
        Assert.assertTrue(dispatcher.dispatchIfNotYetNotified(DAY_START + DAY, notification));

        Assert.assertEquals(2, notification.runCount);
    }

    @Test
    public void thrownExceptionPropagatesRecordsNothingAndRetryNotifiesExactlyOnce() {
        SharedPreferences preferences = newPreferences();
        ApkUpdateDailyNotificationGate gate = new ApkUpdateDailyNotificationGate(preferences);
        ApkUpdateDailyNotificationDispatcher dispatcher = new ApkUpdateDailyNotificationDispatcher(gate);
        long failedAt = DAY_START + 11 * 3_600_000L;
        RuntimeException failure = new IllegalStateException("notify failed");
        CountingNotification retryNotification = new CountingNotification();

        try {
            dispatcher.dispatchIfNotYetNotified(failedAt, () -> {
                throw failure;
            });
            Assert.fail("expected the notification exception to propagate");
        } catch (IllegalStateException propagated) {
            Assert.assertSame(failure, propagated);
        }
        Assert.assertFalse(gate.hasNotifiedOnUtcDayOf(failedAt));

        Assert.assertTrue(dispatcher.dispatchIfNotYetNotified(failedAt + 60_000L, retryNotification));
        Assert.assertFalse(dispatcher.dispatchIfNotYetNotified(failedAt + 120_000L, retryNotification));
        Assert.assertEquals(1, retryNotification.runCount);
        Assert.assertTrue(gate.hasNotifiedOnUtcDayOf(failedAt));
    }

    @Test
    public void successfulDispatchIsRecordedInTheGate() {
        ApkUpdateDailyNotificationGate gate = new ApkUpdateDailyNotificationGate(newPreferences());
        ApkUpdateDailyNotificationDispatcher dispatcher = new ApkUpdateDailyNotificationDispatcher(gate);
        long now = DAY_START + 5L;

        dispatcher.dispatchIfNotYetNotified(now, new CountingNotification());

        Assert.assertTrue(gate.hasNotifiedOnUtcDayOf(now));
        Assert.assertFalse(gate.hasNotifiedOnUtcDayOf(now + DAY));
    }

    @Test
    public void alreadyRecordedGateSuppressesNotificationWithoutRunningIt() {
        ApkUpdateDailyNotificationGate gate = new ApkUpdateDailyNotificationGate(newPreferences());
        long now = DAY_START + 11 * 3_600_000L;
        gate.recordNotified(now);
        CountingNotification notification = new CountingNotification();

        Assert.assertFalse(new ApkUpdateDailyNotificationDispatcher(gate).dispatchIfNotYetNotified(now, notification));
        Assert.assertEquals(0, notification.runCount);
    }
}
