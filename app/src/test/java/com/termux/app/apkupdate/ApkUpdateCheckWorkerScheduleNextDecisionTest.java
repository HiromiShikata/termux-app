package com.termux.app.apkupdate;

import androidx.work.ListenableWorker;

import org.junit.Assert;
import org.junit.Test;

public class ApkUpdateCheckWorkerScheduleNextDecisionTest {

    @Test
    public void schedulesNextOnlyWhenTheRunIsNotRetried() {
        Object[][] table = {
            {ListenableWorker.Result.success(), true},
            {ListenableWorker.Result.failure(), true},
            {ListenableWorker.Result.retry(), false},
        };

        for (Object[] row : table) {
            ListenableWorker.Result result = (ListenableWorker.Result) row[0];

            Assert.assertEquals(result.toString(), row[1], ApkUpdateCheckWorker.shouldScheduleNext(result));
        }
    }
}
