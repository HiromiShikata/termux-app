package com.termux.app.apkupdate;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;
import androidx.preference.PreferenceManager;

import com.termux.BuildConfig;

import org.json.JSONException;

import java.io.File;
import java.io.IOException;

public class ApkUpdateManager {

    public static final String PREFERENCE_KEY_AUTO_CHECK = "auto_check_for_updates";

    public static final String PREFERENCE_KEY_LAST_CHECK_TIME = "last_update_check_time";

    public static final long NO_CHECK_TIME = 0L;

    public interface CheckListener {
        void onUpdateAvailable(ApkUpdateAvailability availability);

        void onUpToDate(String latestVersionName);

        void onCheckFailed(String message, boolean rateLimited);
    }

    public interface DownloadListener {
        void onDownloaded(File apkFile);

        void onDownloadFailed(String message);
    }

    public interface PreviousBuildsListener {
        void onPreviousBuilds(java.util.List<ApkRelease> previousBuilds);

        void onPreviousBuildsFailed(String message, boolean rateLimited);
    }

    private final Context context;
    private final ApkUpdateGuide updateGuide;
    private final GithubReleaseClient releaseClient;
    private final GithubAtomReleaseFeedParser atomReleaseFeedParser;
    private final AtomReleaseJsonSynthesizer atomReleaseJsonSynthesizer;
    private final ApkUpdatePlanner updatePlanner;
    private final GithubReleaseListParser releaseListParser;
    private final PreviousReleaseSelector previousReleaseSelector;
    private final ApkDownloader apkDownloader;
    private final ExpectedSha256Resolver expectedSha256Resolver;
    private final ApkFileValidator apkFileValidator;
    private final Handler mainHandler;
    private final boolean postDownloadCallbacks;

    public ApkUpdateManager(Context context) {
        this.context = context.getApplicationContext();
        this.updateGuide = new ApkUpdateGuide();
        this.releaseClient = new GithubReleaseClient();
        this.atomReleaseFeedParser = new GithubAtomReleaseFeedParser();
        this.atomReleaseJsonSynthesizer =
            new AtomReleaseJsonSynthesizer(updateGuide.getReleasesOwner(), updateGuide.getReleasesRepo());
        this.updatePlanner = new ApkUpdatePlanner();
        this.releaseListParser = new GithubReleaseListParser();
        this.previousReleaseSelector = new PreviousReleaseSelector();
        this.apkDownloader = new ApkDownloader(this.context);
        this.expectedSha256Resolver = new ExpectedSha256Resolver(new Sha256SumsUrlResolver(),
            releaseClient::fetchReleaseSha256Sums, new Sha256SumsParser());
        this.apkFileValidator = new ApkFileValidator();
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.postDownloadCallbacks = true;
    }

    ApkUpdateManager(Context context, ExpectedSha256Resolver expectedSha256Resolver, ApkDownloader apkDownloader) {
        this.context = context.getApplicationContext();
        this.updateGuide = new ApkUpdateGuide();
        this.releaseClient = new GithubReleaseClient();
        this.atomReleaseFeedParser = new GithubAtomReleaseFeedParser();
        this.atomReleaseJsonSynthesizer =
            new AtomReleaseJsonSynthesizer(updateGuide.getReleasesOwner(), updateGuide.getReleasesRepo());
        this.updatePlanner = new ApkUpdatePlanner();
        this.releaseListParser = new GithubReleaseListParser();
        this.previousReleaseSelector = new PreviousReleaseSelector();
        this.apkDownloader = apkDownloader;
        this.expectedSha256Resolver = expectedSha256Resolver;
        this.apkFileValidator = new ApkFileValidator();
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.postDownloadCallbacks = false;
    }

    public static boolean isAutoCheckEnabled(Context context) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        return preferences.getBoolean(PREFERENCE_KEY_AUTO_CHECK, false);
    }

    public static long getLastCheckTime(Context context) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        return preferences.getLong(PREFERENCE_KEY_LAST_CHECK_TIME, NO_CHECK_TIME);
    }

    public static void recordCheckTime(Context context, long epochMillis) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        preferences.edit().putLong(PREFERENCE_KEY_LAST_CHECK_TIME, epochMillis).apply();
    }

    public void checkForUpdate(CheckListener listener) {
        new Thread(() -> {
            try {
                String json = resolveLatestReleaseJson();
                ApkUpdateAvailability availability =
                    updatePlanner.plan(json, BuildConfig.VERSION_NAME, Build.SUPPORTED_ABIS);
                if (availability.isUpdateAvailable()) {
                    mainHandler.post(() -> {
                        recordCheckTime(context, System.currentTimeMillis());
                        listener.onUpdateAvailable(availability);
                    });
                } else {
                    mainHandler.post(() -> {
                        recordCheckTime(context, System.currentTimeMillis());
                        listener.onUpToDate(availability.getLatestVersionName());
                    });
                }
            } catch (GithubRateLimitedException rateLimitedException) {
                String message = messageOf(rateLimitedException);
                mainHandler.post(() -> listener.onCheckFailed(message, true));
            } catch (Exception exception) {
                String message = messageOf(exception);
                mainHandler.post(() -> listener.onCheckFailed(message, false));
            }
        }).start();
    }

    private String resolveLatestReleaseJson() throws Exception {
        try {
            return releaseClient.fetchLatestReleaseJson(updateGuide.getReleasesLatestApiUrl());
        } catch (GithubRateLimitedException rateLimitedException) {
            String atomFeed = releaseClient.fetchReleasesAtomFeed(updateGuide.getReleasesAtomFeedUrl());
            String latestTagName = atomReleaseFeedParser.parseLatestTagName(atomFeed);
            if (latestTagName == null) {
                throw rateLimitedException;
            }
            return atomReleaseJsonSynthesizer.synthesizeReleaseJson(latestTagName);
        }
    }

    private static String messageOf(Exception exception) {
        return exception.getMessage() != null ? exception.getMessage() : exception.toString();
    }

    public void fetchPreviousBuilds(String currentVersionName, PreviousBuildsListener listener) {
        new Thread(() -> {
            try {
                String json = releaseClient.fetchReleasesListJson(updateGuide.getReleasesListApiUrl());
                java.util.List<ApkRelease> releases = releaseListParser.parseReleases(json);
                java.util.List<ApkRelease> previousBuilds =
                    previousReleaseSelector.selectOlderThan(releases, currentVersionName);
                mainHandler.post(() -> listener.onPreviousBuilds(previousBuilds));
            } catch (GithubRateLimitedException rateLimitedException) {
                String message = messageOf(rateLimitedException);
                mainHandler.post(() -> listener.onPreviousBuildsFailed(message, true));
            } catch (Exception exception) {
                String message = messageOf(exception);
                mainHandler.post(() -> listener.onPreviousBuildsFailed(message, false));
            }
        }).start();
    }

    public java.util.List<ApkRelease> fetchReleasesNewestFirstPaginated(String installedVersionName) throws IOException {
        java.util.List<ApkRelease> releasesNewestFirst = new java.util.ArrayList<>();
        int page = 1;
        while (true) {
            String json = releaseClient.fetchReleasesListJson(updateGuide.getReleasesListApiPageUrl(page));
            java.util.List<ApkRelease> pageReleases;
            try {
                pageReleases = releaseListParser.parseReleases(json);
            } catch (JSONException exception) {
                throw new IOException("Malformed release list page " + page, exception);
            }
            releasesNewestFirst.addAll(pageReleases);
            if (!ReleasePagination.hasMorePagesToRead(pageReleases, ApkUpdateGuide.RELEASES_LIST_PAGE_SIZE,
                installedVersionName)) {
                return releasesNewestFirst;
            }
            page++;
        }
    }

    public void downloadApk(String downloadUrl, String assetName, long expectedSizeBytes, DownloadListener listener) {
        new Thread(() -> {
            try {
                String expectedSha256 = resolveExpectedSha256(downloadUrl, assetName);
                File apkFile = apkDownloader.download(downloadUrl, sanitizeFileName(assetName));
                String invalidReason = apkFileValidator.validate(apkFile, expectedSha256, expectedSizeBytes);
                if (invalidReason != null) {
                    apkFile.delete();
                    notifyDownloadFailed(listener, invalidReason);
                    return;
                }
                File downloadedApkFile = apkFile;
                notifyDownloaded(listener, downloadedApkFile);
            } catch (Exception exception) {
                String message = exception.getMessage() != null ? exception.getMessage() : exception.toString();
                notifyDownloadFailed(listener, message);
            }
        }).start();
    }

    private void notifyDownloaded(DownloadListener listener, File apkFile) {
        if (postDownloadCallbacks) {
            mainHandler.post(() -> listener.onDownloaded(apkFile));
        } else {
            listener.onDownloaded(apkFile);
        }
    }

    private void notifyDownloadFailed(DownloadListener listener, String message) {
        if (postDownloadCallbacks) {
            mainHandler.post(() -> listener.onDownloadFailed(message));
        } else {
            listener.onDownloadFailed(message);
        }
    }

    private String resolveExpectedSha256(String downloadUrl, String assetName) throws IOException {
        return expectedSha256Resolver.resolve(downloadUrl, assetName);
    }

    private String sanitizeFileName(String assetName) {
        String name = assetName.replace('/', '_').replace('\\', '_');
        if (!name.endsWith(".apk")) {
            name = name + ".apk";
        }
        return name;
    }
}
