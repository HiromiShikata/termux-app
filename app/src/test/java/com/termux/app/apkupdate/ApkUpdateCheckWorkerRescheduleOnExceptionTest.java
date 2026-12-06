package com.termux.app.apkupdate;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;
import androidx.work.ListenableWorker;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.WorkerFactory;
import androidx.work.WorkerParameters;
import androidx.work.testing.TestWorkerBuilder;
import androidx.work.testing.WorkManagerTestInitHelper;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

@RunWith(RobolectricTestRunner.class)
public class ApkUpdateCheckWorkerRescheduleOnExceptionTest {

    private Context context;

    private static final class CheckOutcomeCase {
        final String name;
        final Supplier<ListenableWorker.Result> check;
        final ListenableWorker.Result expectedResult;
        final boolean expectedNextCheckEnqueued;

        CheckOutcomeCase(String name, Supplier<ListenableWorker.Result> check,
                         ListenableWorker.Result expectedResult, boolean expectedNextCheckEnqueued) {
            this.name = name;
            this.check = check;
            this.expectedResult = expectedResult;
            this.expectedNextCheckEnqueued = expectedNextCheckEnqueued;
        }
    }

    private static final class StubbedCheckWorker extends ApkUpdateCheckWorker {
        private final Supplier<Result> check;

        StubbedCheckWorker(Context context, WorkerParameters params, Supplier<Result> check) {
            super(context, params);
            this.check = check;
        }

        @NonNull
        @Override
        Result checkAndPrepare() {
            return check.get();
        }
    }

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        PreferenceManager.getDefaultSharedPreferences(context).edit().clear().commit();
        WorkManagerTestInitHelper.initializeTestWorkManager(context);
    }

    private ListenableWorker.Result runDoWork(Supplier<ListenableWorker.Result> check) {
        WorkerFactory factory = new WorkerFactory() {
            @Override
            public ListenableWorker createWorker(@NonNull Context appContext,
                                                 @NonNull String workerClassName,
                                                 @NonNull WorkerParameters workerParameters) {
                return new StubbedCheckWorker(appContext, workerParameters, check);
            }
        };
        ApkUpdateCheckWorker worker = (ApkUpdateCheckWorker) TestWorkerBuilder
            .from(context, ApkUpdateCheckWorker.class, Executors.newSingleThreadExecutor())
            .setWorkerFactory(factory)
            .build();
        return worker.doWork();
    }

    private boolean isNextCheckEnqueued() throws Exception {
        List<WorkInfo> infos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork(ApkUpdateCheckWorker.WORK_NAME).get();
        return infos.size() == 1 && infos.get(0).getState() == WorkInfo.State.ENQUEUED;
    }

    @Test
    public void nextDailyCheckIsScheduledUnlessTheRunExplicitlyRetries() throws Exception {
        CheckOutcomeCase[] cases = new CheckOutcomeCase[] {
            new CheckOutcomeCase("throws unexpected exception", () -> {
                throw new IllegalStateException("unexpected failure inside the check");
            }, ListenableWorker.Result.failure(), true),
            new CheckOutcomeCase("throws an Error", () -> {
                throw new AssertionError("error raised inside the check");
            }, null, true),
            new CheckOutcomeCase("returns success", ListenableWorker.Result::success,
                ListenableWorker.Result.success(), true),
            new CheckOutcomeCase("returns failure", ListenableWorker.Result::failure,
                ListenableWorker.Result.failure(), true),
            new CheckOutcomeCase("returns retry", ListenableWorker.Result::retry,
                ListenableWorker.Result.retry(), false),
        };
        for (CheckOutcomeCase testCase : cases) {
            WorkManagerTestInitHelper.initializeTestWorkManager(context);
            ListenableWorker.Result result = null;
            try {
                result = runDoWork(testCase.check);
            } catch (AssertionError error) {
                Assert.assertNull(testCase.name + " propagates only when no result is expected",
                    testCase.expectedResult);
            }
            Assert.assertEquals(testCase.name + " result", testCase.expectedResult, result);
            Assert.assertEquals(testCase.name + " next check enqueued",
                testCase.expectedNextCheckEnqueued, isNextCheckEnqueued());
        }
    }
}
