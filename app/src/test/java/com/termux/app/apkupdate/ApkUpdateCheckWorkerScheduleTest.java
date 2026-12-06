package com.termux.app.apkupdate;

import android.content.Context;

import androidx.preference.PreferenceManager;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.testing.WorkManagerTestInitHelper;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.List;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
public class ApkUpdateCheckWorkerScheduleTest {

    private static final long DAY = 86_400_000L;
    private static final long MINUTE = 60_000L;
    private static final long CLOCK_TOLERANCE_MILLIS = 5_000L;
    private static final long DAY_START = 1_704_067_200_000L;

    private Context context;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        PreferenceManager.getDefaultSharedPreferences(context).edit().clear().commit();
        WorkManagerTestInitHelper.initializeTestWorkManager(context);
    }

    private static void assertNearTimeOfDay(int minuteOfDayUtc, long epochMillis) {
        long difference = Math.floorMod(epochMillis - minuteOfDayUtc * MINUTE, DAY);
        long circularDistance = Math.min(difference, DAY - difference);
        Assert.assertTrue("epoch " + epochMillis + " is " + circularDistance + " ms from " + minuteOfDayUtc,
            circularDistance <= CLOCK_TOLERANCE_MILLIS);
    }

    private List<WorkInfo> workInfos() throws Exception {
        return WorkManager.getInstance(context).getWorkInfosForUniqueWork(ApkUpdateCheckWorker.WORK_NAME).get();
    }

    @Test
    public void workNameIsStable() {
        Assert.assertEquals("ApkUpdatePeriodicCheck", ApkUpdateCheckWorker.WORK_NAME);
    }

    @Test
    public void buildWorkRequestIsDailyWithComputedDelayAndNetworkConstraint() {
        long[][] table = {
            {DAY_START + 10 * 60 * MINUTE, 660},
            {DAY_START + 11 * 60 * MINUTE, 660},
            {DAY_START + (23 * 60 + 30) * MINUTE, 10},
            {DAY_START + 12_345L, 0},
            {DAY_START + 777L, 1439},
        };

        for (long[] row : table) {
            PeriodicWorkRequest request = ApkUpdateCheckWorker.buildWorkRequest(row[0], (int) row[1]);

            Assert.assertEquals(DAY, request.getWorkSpec().intervalDuration);
            Assert.assertEquals(ApkUpdateDailyCheckSchedule.computeInitialDelayMillis(row[0], (int) row[1]),
                request.getWorkSpec().initialDelay);
            Assert.assertEquals(ApkUpdateCheckWorker.class.getName(), request.getWorkSpec().workerClassName);
            Constraints constraints = request.getWorkSpec().constraints;
            Assert.assertEquals(NetworkType.CONNECTED, constraints.getRequiredNetworkType());
        }
    }

    @Test
    public void scheduleWithDefaultTimeEnqueuesOneUniqueDailyWorkAtNextElevenUtc() throws Exception {
        long before = System.currentTimeMillis();
        ApkUpdateCheckWorker.schedule(context);
        long after = System.currentTimeMillis();

        List<WorkInfo> infos = workInfos();
        Assert.assertEquals(1, infos.size());
        WorkInfo info = infos.get(0);
        Assert.assertEquals(DAY, info.getPeriodicityInfo().getRepeatIntervalMillis());
        long next = info.getNextScheduleTimeMillis();
        assertNearTimeOfDay(660, next);
        Assert.assertTrue(next > before);
        Assert.assertTrue(next <= after + DAY);
        Assert.assertEquals(before + ApkUpdateDailyCheckSchedule.computeInitialDelayMillis(before, 660), next,
            after - before + 1000L);
    }

    @Test
    public void changingTimeAndSchedulingAgainReplacesTheSameUniqueWork() throws Exception {
        ApkUpdateCheckWorker.schedule(context);
        new ApkUpdateDailyCheckTimeSettings(PreferenceManager.getDefaultSharedPreferences(context))
            .setMinuteOfDayUtc(75);

        long before = System.currentTimeMillis();
        ApkUpdateCheckWorker.schedule(context);

        List<WorkInfo> infos = workInfos();
        Assert.assertEquals(1, infos.size());
        WorkInfo info = infos.get(0);
        Assert.assertEquals(DAY, info.getPeriodicityInfo().getRepeatIntervalMillis());
        long next = info.getNextScheduleTimeMillis();
        assertNearTimeOfDay(75, next);
        Assert.assertTrue(next > before);
        Assert.assertTrue(next <= System.currentTimeMillis() + DAY);
    }

    @Test
    public void scheduleMigratesLegacySixHourWorkToDailyInterval() throws Exception {
        PeriodicWorkRequest legacy = new PeriodicWorkRequest.Builder(
            ApkUpdateCheckWorker.class, 6L, TimeUnit.HOURS)
            .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            ApkUpdateCheckWorker.WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, legacy).getResult().get();
        Assert.assertEquals(6L * 3_600_000L, workInfos().get(0).getPeriodicityInfo().getRepeatIntervalMillis());

        ApkUpdateCheckWorker.schedule(context);

        List<WorkInfo> infos = workInfos();
        Assert.assertEquals(1, infos.size());
        Assert.assertEquals(DAY, infos.get(0).getPeriodicityInfo().getRepeatIntervalMillis());
        assertNearTimeOfDay(660, infos.get(0).getNextScheduleTimeMillis());
    }

    @Test
    public void scheduleTwiceWithSameTimeKeepsSingleDailyWork() throws Exception {
        ApkUpdateCheckWorker.schedule(context);
        ApkUpdateCheckWorker.schedule(context);

        List<WorkInfo> infos = workInfos();
        Assert.assertEquals(1, infos.size());
        Assert.assertEquals(DAY, infos.get(0).getPeriodicityInfo().getRepeatIntervalMillis());
    }
}
