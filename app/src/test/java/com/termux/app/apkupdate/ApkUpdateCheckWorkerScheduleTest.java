package com.termux.app.apkupdate;

import android.content.Context;

import androidx.preference.PreferenceManager;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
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

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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

    private List<WorkInfo> workInfos(String uniqueName) throws Exception {
        return WorkManager.getInstance(context).getWorkInfosForUniqueWork(uniqueName).get();
    }

    private List<WorkInfo> pendingWorkInfos(String uniqueName) throws Exception {
        List<WorkInfo> pending = new ArrayList<>();
        for (WorkInfo info : workInfos(uniqueName)) {
            if (!info.getState().isFinished()) {
                pending.add(info);
            }
        }
        return pending;
    }

    private void setStoredMinute(int minuteOfDayUtc) {
        new ApkUpdateDailyCheckTimeSettings(PreferenceManager.getDefaultSharedPreferences(context))
            .setMinuteOfDayUtc(minuteOfDayUtc);
    }

    @Test
    public void workNamesAreStable() {
        Assert.assertEquals("ApkUpdateDailyCheck", ApkUpdateCheckWorker.WORK_NAME);
        Assert.assertEquals("ApkUpdatePeriodicCheck", ApkUpdateCheckWorker.LEGACY_PERIODIC_WORK_NAME);
    }

    @Test
    public void buildWorkRequestIsOneTimeWithComputedDelayAndNetworkConstraint() {
        long[][] table = {
            {DAY_START + 10 * 60 * MINUTE, 660},
            {DAY_START + 11 * 60 * MINUTE, 660},
            {DAY_START + (23 * 60 + 30) * MINUTE, 10},
            {DAY_START + 12_345L, 0},
            {DAY_START + 777L, 1439},
        };

        for (long[] row : table) {
            OneTimeWorkRequest request = ApkUpdateCheckWorker.buildWorkRequest(row[0], (int) row[1]);

            Assert.assertEquals(0L, request.getWorkSpec().intervalDuration);
            Assert.assertEquals(ApkUpdateDailyCheckSchedule.computeInitialDelayMillis(row[0], (int) row[1]),
                request.getWorkSpec().initialDelay);
            Assert.assertEquals(ApkUpdateCheckWorker.class.getName(), request.getWorkSpec().workerClassName);
            Constraints constraints = request.getWorkSpec().constraints;
            Assert.assertEquals(NetworkType.CONNECTED, constraints.getRequiredNetworkType());
        }
    }

    @Test
    public void scheduleWithDefaultTimeEnqueuesOneUniqueWorkAtNextElevenUtc() throws Exception {
        long before = System.currentTimeMillis();
        ApkUpdateCheckWorker.schedule(context);
        long after = System.currentTimeMillis();

        List<WorkInfo> infos = workInfos(ApkUpdateCheckWorker.WORK_NAME);
        Assert.assertEquals(1, infos.size());
        WorkInfo info = infos.get(0);
        Assert.assertEquals(WorkInfo.State.ENQUEUED, info.getState());
        Assert.assertNull(info.getPeriodicityInfo());
        long next = info.getNextScheduleTimeMillis();
        assertNearTimeOfDay(660, next);
        Assert.assertTrue(next > before - CLOCK_TOLERANCE_MILLIS);
        Assert.assertTrue(next <= after + DAY + CLOCK_TOLERANCE_MILLIS);
    }

    @Test
    public void scheduleUsesStoredMinute() throws Exception {
        int[] minutes = {0, 75, 1439};

        for (int minute : minutes) {
            WorkManager.getInstance(context).cancelAllWork().getResult().get();
            setStoredMinute(minute);

            ApkUpdateCheckWorker.schedule(context);

            List<WorkInfo> pending = pendingWorkInfos(ApkUpdateCheckWorker.WORK_NAME);
            Assert.assertEquals("minute " + minute, 1, pending.size());
            assertNearTimeOfDay(minute, pending.get(0).getNextScheduleTimeMillis());
        }
    }

    @Test
    public void scheduleCalledAgainLeavesPendingWorkUntouched() throws Exception {
        ApkUpdateCheckWorker.schedule(context);
        UUID pendingId = workInfos(ApkUpdateCheckWorker.WORK_NAME).get(0).getId();
        long pendingNext = workInfos(ApkUpdateCheckWorker.WORK_NAME).get(0).getNextScheduleTimeMillis();

        ApkUpdateCheckWorker.schedule(context);
        ApkUpdateCheckWorker.schedule(context);

        List<WorkInfo> infos = workInfos(ApkUpdateCheckWorker.WORK_NAME);
        Assert.assertEquals(1, infos.size());
        Assert.assertEquals(pendingId, infos.get(0).getId());
        Assert.assertEquals(WorkInfo.State.ENQUEUED, infos.get(0).getState());
        Assert.assertEquals(pendingNext, infos.get(0).getNextScheduleTimeMillis());
    }

    @Test
    public void scheduleDoesNotReplacePendingWorkEvenWhenStoredTimeChangedMeanwhile() throws Exception {
        ApkUpdateCheckWorker.schedule(context);
        UUID pendingId = workInfos(ApkUpdateCheckWorker.WORK_NAME).get(0).getId();
        setStoredMinute(75);

        ApkUpdateCheckWorker.schedule(context);

        List<WorkInfo> infos = workInfos(ApkUpdateCheckWorker.WORK_NAME);
        Assert.assertEquals(1, infos.size());
        Assert.assertEquals(pendingId, infos.get(0).getId());
        assertNearTimeOfDay(660, infos.get(0).getNextScheduleTimeMillis());
    }

    @Test
    public void rescheduleReplacesPendingWorkWithNewDelayImmediately() throws Exception {
        ApkUpdateCheckWorker.schedule(context);
        UUID previousId = workInfos(ApkUpdateCheckWorker.WORK_NAME).get(0).getId();
        setStoredMinute(75);

        ApkUpdateCheckWorker.reschedule(context);

        List<WorkInfo> pending = pendingWorkInfos(ApkUpdateCheckWorker.WORK_NAME);
        Assert.assertEquals(1, pending.size());
        Assert.assertNotEquals(previousId, pending.get(0).getId());
        assertNearTimeOfDay(75, pending.get(0).getNextScheduleTimeMillis());
    }

    @Test
    public void rescheduleWithoutPendingWorkEnqueuesOne() throws Exception {
        setStoredMinute(300);

        ApkUpdateCheckWorker.reschedule(context);

        List<WorkInfo> pending = pendingWorkInfos(ApkUpdateCheckWorker.WORK_NAME);
        Assert.assertEquals(1, pending.size());
        assertNearTimeOfDay(300, pending.get(0).getNextScheduleTimeMillis());
    }

    @Test
    public void scheduleCancelsLegacyPeriodicWorkAndEnqueuesOneDailyWork() throws Exception {
        PeriodicWorkRequest legacy = new PeriodicWorkRequest.Builder(
            ApkUpdateCheckWorker.class, 6L, TimeUnit.HOURS)
            .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            ApkUpdateCheckWorker.LEGACY_PERIODIC_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, legacy)
            .getResult().get();
        Assert.assertEquals(1, pendingWorkInfos(ApkUpdateCheckWorker.LEGACY_PERIODIC_WORK_NAME).size());

        ApkUpdateCheckWorker.schedule(context);

        Assert.assertEquals(0, pendingWorkInfos(ApkUpdateCheckWorker.LEGACY_PERIODIC_WORK_NAME).size());
        for (WorkInfo info : workInfos(ApkUpdateCheckWorker.LEGACY_PERIODIC_WORK_NAME)) {
            Assert.assertEquals(WorkInfo.State.CANCELLED, info.getState());
        }
        List<WorkInfo> pending = pendingWorkInfos(ApkUpdateCheckWorker.WORK_NAME);
        Assert.assertEquals(1, pending.size());
        Assert.assertNull(pending.get(0).getPeriodicityInfo());
        assertNearTimeOfDay(660, pending.get(0).getNextScheduleTimeMillis());
    }

    @Test
    public void rescheduleAlsoCancelsLegacyPeriodicWork() throws Exception {
        PeriodicWorkRequest legacy = new PeriodicWorkRequest.Builder(
            ApkUpdateCheckWorker.class, 6L, TimeUnit.HOURS)
            .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            ApkUpdateCheckWorker.LEGACY_PERIODIC_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, legacy)
            .getResult().get();

        ApkUpdateCheckWorker.reschedule(context);

        Assert.assertEquals(0, pendingWorkInfos(ApkUpdateCheckWorker.LEGACY_PERIODIC_WORK_NAME).size());
        Assert.assertEquals(1, pendingWorkInfos(ApkUpdateCheckWorker.WORK_NAME).size());
    }

    @Test
    public void scheduleNextAfterFinishedRunLeavesExactlyOnePendingWorkAtNextTarget() throws Exception {
        setStoredMinute(75);
        ApkUpdateCheckWorker.schedule(context);
        UUID finishedId = workInfos(ApkUpdateCheckWorker.WORK_NAME).get(0).getId();
        WorkManager.getInstance(context).cancelWorkById(finishedId).getResult().get();
        Assert.assertEquals(0, pendingWorkInfos(ApkUpdateCheckWorker.WORK_NAME).size());

        long before = System.currentTimeMillis();
        ApkUpdateCheckWorker.scheduleNext(context);

        List<WorkInfo> pending = pendingWorkInfos(ApkUpdateCheckWorker.WORK_NAME);
        Assert.assertEquals(1, pending.size());
        Assert.assertNotEquals(finishedId, pending.get(0).getId());
        assertNearTimeOfDay(75, pending.get(0).getNextScheduleTimeMillis());
        Assert.assertTrue(pending.get(0).getNextScheduleTimeMillis() > before - CLOCK_TOLERANCE_MILLIS);
    }

    @Test
    public void scheduleNextWithoutAnyPriorWorkEnqueuesOneAtStoredTime() throws Exception {
        setStoredMinute(1000);

        ApkUpdateCheckWorker.scheduleNext(context);

        List<WorkInfo> pending = pendingWorkInfos(ApkUpdateCheckWorker.WORK_NAME);
        Assert.assertEquals(1, pending.size());
        assertNearTimeOfDay(1000, pending.get(0).getNextScheduleTimeMillis());
    }
}
