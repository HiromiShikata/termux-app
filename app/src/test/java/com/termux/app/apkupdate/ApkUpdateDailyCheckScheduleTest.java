package com.termux.app.apkupdate;

import org.junit.Assert;
import org.junit.Test;

public class ApkUpdateDailyCheckScheduleTest {

    private static final long MINUTE = 60_000L;
    private static final long DAY_START = 1_704_067_200_000L;

    @Test
    public void oneDayMillisIsTwentyFourHours() {
        Assert.assertEquals(86_400_000L, ApkUpdateDailyCheckSchedule.ONE_DAY_MILLIS);
    }

    @Test
    public void computesDelayToNextOccurrenceOfUtcTimeOfDay() {
        long[][] table = {
            {DAY_START + 10 * 60 * MINUTE, 660, 60 * MINUTE},
            {DAY_START + 12 * 60 * MINUTE, 660, 23 * 60 * MINUTE},
            {DAY_START + 11 * 60 * MINUTE, 660, 86_400_000L},
            {DAY_START + 11 * 60 * MINUTE + 1, 660, 86_400_000L - 1},
            {DAY_START + 11 * 60 * MINUTE - 1, 660, 1},
            {DAY_START + (23 * 60 + 30) * MINUTE, 10, 40 * MINUTE},
            {DAY_START, 0, 86_400_000L},
            {DAY_START + 1, 0, 86_400_000L - 1},
            {DAY_START + (23 * 60 + 59) * MINUTE, 0, MINUTE},
            {DAY_START, 1439, 1439 * MINUTE},
            {DAY_START + (23 * 60 + 59) * MINUTE, 1439, 86_400_000L},
            {DAY_START + (23 * 60 + 59) * MINUTE + 30_000L, 1439, 86_400_000L - 30_000L},
            {DAY_START + 5 * 86_400_000L + 12_345L, 660, 660 * MINUTE - 12_345L},
            {DAY_START + 7 * 86_400_000L + 13 * 60 * MINUTE + 777L, 660, 22 * 60 * MINUTE - 777L},
            {1_717_171_717_171L, 905, expectedDelay(1_717_171_717_171L, 905)},
        };

        for (long[] row : table) {
            long delay = ApkUpdateDailyCheckSchedule.computeInitialDelayMillis(row[0], (int) row[1]);

            Assert.assertEquals("now=" + row[0] + " minute=" + row[1], row[2], delay);
            Assert.assertTrue(delay > 0L);
            Assert.assertTrue(delay <= ApkUpdateDailyCheckSchedule.ONE_DAY_MILLIS);
            Assert.assertEquals((row[1] * MINUTE), Math.floorMod(row[0] + delay, 86_400_000L));
        }
    }

    private static long expectedDelay(long now, int minuteOfDayUtc) {
        long target = minuteOfDayUtc * MINUTE;
        long sinceMidnight = Math.floorMod(now, 86_400_000L);
        long delay = target - sinceMidnight;
        return delay > 0 ? delay : delay + 86_400_000L;
    }
}
