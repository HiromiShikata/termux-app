package com.termux.app.apkupdate;

import androidx.work.ListenableWorker;

import org.junit.Assert;
import org.junit.Test;

import java.util.Optional;

public class ApkUpdateCheckWorkerBackgroundRunResultTest {

    private static final class RunResultCase {
        final String name;
        final BackgroundDownloadRun.Status status;
        final Optional<ApkUpdateBackgroundPreparation.Outcome> outcome;
        final boolean interrupted;
        final Throwable unexpectedFailure;
        final ListenableWorker.Result expected;

        RunResultCase(String name, BackgroundDownloadRun.Status status,
                      Optional<ApkUpdateBackgroundPreparation.Outcome> outcome, boolean interrupted,
                      Throwable unexpectedFailure, ListenableWorker.Result expected) {
            this.name = name;
            this.status = status;
            this.outcome = outcome;
            this.interrupted = interrupted;
            this.unexpectedFailure = unexpectedFailure;
            this.expected = expected;
        }
    }

    @Test
    public void unexpectedFailureFailsTheRunAndOtherOutcomesKeepTheirDecision() {
        RunResultCase[] cases = new RunResultCase[] {
            new RunResultCase("unexpected failure", BackgroundDownloadRun.Status.TIMED_OUT, Optional.empty(), false,
                new IllegalStateException("download blew up"), ListenableWorker.Result.failure()),
            new RunResultCase("unexpected Error", BackgroundDownloadRun.Status.TIMED_OUT, Optional.empty(), false,
                new OutOfMemoryError("out of memory while downloading"), ListenableWorker.Result.failure()),
            new RunResultCase("notified", BackgroundDownloadRun.Status.RAN,
                Optional.of(ApkUpdateBackgroundPreparation.Outcome.NOTIFIED), false, null,
                ListenableWorker.Result.success()),
            new RunResultCase("release list failed asks retry", BackgroundDownloadRun.Status.RAN,
                Optional.of(ApkUpdateBackgroundPreparation.Outcome.RELEASE_LIST_FAILED), false, null,
                ListenableWorker.Result.retry()),
            new RunResultCase("slot lost asks retry", BackgroundDownloadRun.Status.SLOT_LOST, Optional.empty(),
                false, null, ListenableWorker.Result.retry()),
            new RunResultCase("interrupted asks retry", BackgroundDownloadRun.Status.TIMED_OUT, Optional.empty(),
                true, null, ListenableWorker.Result.retry()),
            new RunResultCase("timed out succeeds", BackgroundDownloadRun.Status.TIMED_OUT, Optional.empty(),
                false, null, ListenableWorker.Result.success()),
        };
        for (RunResultCase testCase : cases) {
            Assert.assertEquals(testCase.name, testCase.expected,
                ApkUpdateCheckWorker.resolveBackgroundRunResult(testCase.status, testCase.outcome,
                    testCase.interrupted, testCase.unexpectedFailure));
        }
    }
}
