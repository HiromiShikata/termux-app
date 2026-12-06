package com.termux.app.apkupdate;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.PreferenceManager;
import androidx.work.Constraints;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.termux.BuildConfig;
import com.termux.shared.logger.Logger;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public class ApkUpdateCheckWorker extends Worker {

    public static final String WORK_NAME = "ApkUpdateDailyCheck";
    public static final String LEGACY_PERIODIC_WORK_NAME = "ApkUpdatePeriodicCheck";
    private static final String LOG_TAG = "ApkUpdateCheckWorker";
    private static final long OUTCOME_TIMEOUT_MINUTES = 10L;

    public ApkUpdateCheckWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Result result = Result.failure();
        try {
            result = checkAndPrepare();
        } catch (Throwable throwable) {
            Logger.logStackTraceWithMessage(LOG_TAG, "APK update background check threw unexpectedly", throwable);
            result = Result.failure();
        } finally {
            if (shouldScheduleNext(result)) {
                scheduleNext(getApplicationContext());
            }
        }
        return result;
    }

    static Result resolveBackgroundRunResult(BackgroundDownloadRun.Status status,
                                             Optional<ApkUpdateBackgroundPreparation.Outcome> preparationOutcome,
                                             boolean interrupted, @Nullable Throwable unexpectedFailure) {
        if (unexpectedFailure != null) {
            return Result.failure();
        }
        return BackgroundPreparationDecision.shouldRetryRun(status, preparationOutcome, interrupted)
            ? Result.retry()
            : Result.success();
    }

    public static boolean shouldScheduleNext(Result result) {
        return !Result.retry().equals(result);
    }

    @NonNull
    Result checkAndPrepare() {
        Context context = getApplicationContext();
        ApkUpdateManager manager = new ApkUpdateManager(context);
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Result> outcome = new AtomicReference<>(Result.success());
        manager.checkForUpdate(new ApkUpdateManager.CheckListener() {
            @Override
            public void onUpdateAvailable(ApkUpdateAvailability availability) {
                new Thread(() -> {
                    Optional<ApkUpdateBackgroundPreparation.Outcome> preparationOutcome = Optional.empty();
                    boolean interrupted = false;
                    Throwable unexpectedFailure = null;
                    BackgroundDownloadRun.Status status = BackgroundDownloadRun.Status.TIMED_OUT;
                    try {
                        BackgroundDownloadRun.Result<ApkUpdateBackgroundPreparation.Outcome> run =
                            new BackgroundDownloadRun(ApkUpdateUiController.DOWNLOAD_IN_PROGRESS,
                                new DownloadSlotWaiter(ApkUpdateUiController.DOWNLOAD_IN_PROGRESS::get,
                                    (millis) -> Thread.sleep(millis), System::currentTimeMillis,
                                    TimeUnit.MINUTES.toMillis(OUTCOME_TIMEOUT_MINUTES)))
                                .run(() -> prepare(context, manager, availability));
                        preparationOutcome = run.getValue();
                        status = run.getStatus();
                        if (status == BackgroundDownloadRun.Status.TIMED_OUT) {
                            Logger.logError(LOG_TAG,
                                "APK update was still being prepared after the timeout; skipping background download");
                        } else if (status == BackgroundDownloadRun.Status.SLOT_LOST) {
                            Logger.logInfo(LOG_TAG,
                                "A foreground APK download took the slot again; retrying the background preparation soon");
                        }
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        interrupted = true;
                        Logger.logError(LOG_TAG, "APK update background preparation was interrupted");
                    } catch (Throwable throwable) {
                        unexpectedFailure = throwable;
                        Logger.logStackTraceWithMessage(LOG_TAG,
                            "APK update background preparation threw unexpectedly", throwable);
                    } finally {
                        outcome.set(resolveBackgroundRunResult(status, preparationOutcome, interrupted,
                            unexpectedFailure));
                        latch.countDown();
                    }
                }).start();
            }

            @Override
            public void onUpToDate(String latestVersionName) {
                latch.countDown();
            }

            @Override
            public void onCheckFailed(String message, boolean rateLimited) {
                Logger.logError(LOG_TAG, "APK update background check failed: " + message);
                latch.countDown();
            }
        });
        try {
            if (!latch.await(OUTCOME_TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
                Logger.logError(LOG_TAG, "APK update background check did not finish in time");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.retry();
        }
        return outcome.get();
    }

    private static ApkUpdateBackgroundPreparation.Outcome prepare(Context context, ApkUpdateManager manager,
                                                                  ApkUpdateAvailability availability) {
        ApkUpdateBackgroundPreparation preparation = new ApkUpdateBackgroundPreparation(
            BuildConfig.VERSION_NAME,
            cachedAvailability -> findValidatedCachedApk(context, cachedAvailability),
            downloadAvailability -> downloadBlocking(manager, downloadAvailability),
            () -> fetchReleasesBlocking(manager),
            (notifiedAvailability, apkFile, changesText) ->
                saveAndNotify(context, notifiedAvailability, apkFile, changesText));
        return preparation.run(availability);
    }

    @Nullable
    private static File findValidatedCachedApk(Context context, ApkUpdateAvailability availability) {
        ApkUpdateAvailability pendingAvailability =
            new ApkUpdatePendingState(new SharedPreferencesApkUpdatePendingStore(context)).load();
        if (pendingAvailability == null || !isSameReleaseAsset(pendingAvailability, availability)) {
            return null;
        }
        return new ApkUpdateCachedFileResolver().resolveExistingFile(pendingAvailability);
    }

    private static boolean isSameReleaseAsset(ApkUpdateAvailability first, ApkUpdateAvailability second) {
        return first.getLatestVersionName().equals(second.getLatestVersionName())
            && first.getDownloadUrl().equals(second.getDownloadUrl())
            && first.getAssetName().equals(second.getAssetName());
    }

    private static File downloadBlocking(ApkUpdateManager manager, ApkUpdateAvailability availability)
            throws IOException {
        CountDownLatch downloadLatch = new CountDownLatch(1);
        AtomicReference<File> downloadedFile = new AtomicReference<>();
        AtomicReference<String> failureMessage = new AtomicReference<>();
        manager.downloadApk(availability.getDownloadUrl(), availability.getAssetName(),
            availability.getExpectedSizeBytes(), new ApkUpdateManager.DownloadListener() {
                @Override
                public void onDownloaded(File apkFile) {
                    downloadedFile.set(apkFile);
                    downloadLatch.countDown();
                }

                @Override
                public void onDownloadFailed(String message) {
                    failureMessage.set(message);
                    downloadLatch.countDown();
                }
            });
        try {
            if (!downloadLatch.await(OUTCOME_TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
                throw failDownload("download did not finish in time");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw failDownload("download was interrupted");
        }
        if (failureMessage.get() != null) {
            throw failDownload(failureMessage.get());
        }
        return downloadedFile.get();
    }

    private static IOException failDownload(String message) {
        Logger.logError(LOG_TAG, "APK update background download failed: " + message);
        return new IOException(message);
    }

    private static List<ApkRelease> fetchReleasesBlocking(ApkUpdateManager manager) throws IOException {
        try {
            return manager.fetchReleasesNewestFirstPaginated(BuildConfig.VERSION_NAME);
        } catch (IOException exception) {
            Logger.logError(LOG_TAG, "APK update release list fetch failed: " + exception.getMessage());
            throw exception;
        }
    }

    private static void saveAndNotify(Context context, ApkUpdateAvailability availability, File apkFile,
                                      String changesText) {
        ApkUpdateAvailability downloadedAvailability = availability.withDownloadedFilePath(apkFile.getAbsolutePath());
        ApkUpdatePendingState.Store store = new SharedPreferencesApkUpdatePendingStore(context);
        new ApkUpdatePendingState(store).save(downloadedAvailability);
        if (!new ApkInstaller(context).canRequestPackageInstalls()) {
            new ApkUpdateInstallResumeRequest(store).saveResumeRequest(downloadedAvailability);
        }
        long nowEpochMillis = System.currentTimeMillis();
        new ApkUpdateDailyNotificationDispatcher(new ApkUpdateDailyNotificationGate(
            PreferenceManager.getDefaultSharedPreferences(context)))
            .dispatchIfNotYetNotified(nowEpochMillis, () -> ApkUpdateNotifier.notifyDownloadedUpdate(
                context, availability.getLatestVersionName(), apkFile, changesText));
    }

    public static OneTimeWorkRequest buildWorkRequest(long nowEpochMillis, int minuteOfDayUtc) {
        Constraints constraints = new Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build();
        return new OneTimeWorkRequest.Builder(ApkUpdateCheckWorker.class)
            .setInitialDelay(ApkUpdateDailyCheckSchedule.computeInitialDelayMillis(nowEpochMillis, minuteOfDayUtc),
                TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .build();
    }

    public static void schedule(Context context) {
        WorkManager workManager = WorkManager.getInstance(context);
        workManager.cancelUniqueWork(LEGACY_PERIODIC_WORK_NAME);
        enqueue(context, ExistingWorkPolicy.KEEP);
    }

    public static void reschedule(Context context) {
        WorkManager.getInstance(context).cancelUniqueWork(LEGACY_PERIODIC_WORK_NAME);
        enqueue(context, ExistingWorkPolicy.REPLACE);
    }

    public static void scheduleNext(Context context) {
        enqueue(context, ExistingWorkPolicy.APPEND_OR_REPLACE);
    }

    private static void enqueue(Context context, ExistingWorkPolicy policy) {
        int minuteOfDayUtc = new ApkUpdateDailyCheckTimeSettings(
            PreferenceManager.getDefaultSharedPreferences(context)).getMinuteOfDayUtc();
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME, policy, buildWorkRequest(System.currentTimeMillis(), minuteOfDayUtc));
    }
}
