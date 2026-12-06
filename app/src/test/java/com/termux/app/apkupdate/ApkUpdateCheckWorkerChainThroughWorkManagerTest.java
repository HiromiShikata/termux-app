package com.termux.app.apkupdate;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;
import androidx.work.Configuration;
import androidx.work.ListenableWorker;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.WorkerFactory;
import androidx.work.WorkerParameters;
import androidx.work.testing.SynchronousExecutor;
import androidx.work.testing.TestDriver;
import androidx.work.testing.WorkManagerTestInitHelper;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.List;
import java.util.function.Supplier;

@RunWith(RobolectricTestRunner.class)
public class ApkUpdateCheckWorkerChainThroughWorkManagerTest {

    private Context context;

    private static final class CheckEndingCase {
        final String name;
        final Supplier<ListenableWorker.Result> check;

        CheckEndingCase(String name, Supplier<ListenableWorker.Result> check) {
            this.name = name;
            this.check = check;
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
    }

    private TestDriver startTestWorkManager(Supplier<ListenableWorker.Result> check) {
        WorkerFactory factory = new WorkerFactory() {
            @Override
            public ListenableWorker createWorker(@NonNull Context appContext,
                                                 @NonNull String workerClassName,
                                                 @NonNull WorkerParameters workerParameters) {
                return new StubbedCheckWorker(appContext, workerParameters, check);
            }
        };
        Configuration configuration = new Configuration.Builder()
            .setExecutor(new SynchronousExecutor())
            .setWorkerFactory(factory)
            .build();
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration);
        return WorkManagerTestInitHelper.getTestDriver(context);
    }

    @Test
    public void nextDailyRunStaysEnqueuedWhenTheRunningWorkEndsInFailureOrException() throws Exception {
        CheckEndingCase[] cases = new CheckEndingCase[] {
            new CheckEndingCase("check returns failure", ListenableWorker.Result::failure),
            new CheckEndingCase("check throws an exception", () -> {
                throw new IllegalStateException("unexpected failure inside the check");
            }),
            new CheckEndingCase("check returns success", ListenableWorker.Result::success),
        };
        StringBuilder missingNextRun = new StringBuilder();
        for (CheckEndingCase testCase : cases) {
            TestDriver driver = startTestWorkManager(testCase.check);
            ApkUpdateCheckWorker.schedule(context);
            WorkManager workManager = WorkManager.getInstance(context);
            WorkInfo firstRun = workManager.getWorkInfosForUniqueWork(ApkUpdateCheckWorker.WORK_NAME).get().get(0);

            driver.setAllConstraintsMet(firstRun.getId());
            driver.setInitialDelayMet(firstRun.getId());

            List<WorkInfo> infos = workManager.getWorkInfosForUniqueWork(ApkUpdateCheckWorker.WORK_NAME).get();
            boolean nextRunEnqueued = false;
            for (WorkInfo info : infos) {
                if (!info.getId().equals(firstRun.getId()) && info.getState() == WorkInfo.State.ENQUEUED) {
                    nextRunEnqueued = true;
                }
            }
            if (!nextRunEnqueued) {
                missingNextRun.append(testCase.name).append(" -> ").append(infos).append('\n');
            }
        }
        Assert.assertEquals("cases that left no next daily run ENQUEUED", "", missingNextRun.toString());
    }
}
