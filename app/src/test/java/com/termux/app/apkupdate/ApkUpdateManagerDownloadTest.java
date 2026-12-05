package com.termux.app.apkupdate;

import android.content.Context;
import android.os.Looper;

import org.junit.Assert;
import org.junit.Test;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@RunWith(RobolectricTestRunner.class)
public class ApkUpdateManagerDownloadTest {

    private static final String DOWNLOAD_URL = "https://github.com/HiromiShikata/termux-app/releases/download/v1/termux-app_universal.apk";
    private static final String ASSET_NAME = "termux-app_universal.apk";

    @Test
    public void downloadFailsBeforeDownloaderWhenSha256CannotBeResolved() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        AtomicInteger downloaderCalls = new AtomicInteger();
        CountDownLatch failed = new CountDownLatch(1);
        AtomicInteger downloaded = new AtomicInteger();
        ApkUpdateManager manager = new ApkUpdateManager(context,
            new ExpectedSha256Resolver(new Sha256SumsUrlResolver(), url -> "", new Sha256SumsParser()),
            new FakeDownloader(context, downloaderCalls, null));

        manager.downloadApk(null, ASSET_NAME, 0, listener(failed, downloaded));

        Assert.assertTrue(failed.await(5, TimeUnit.SECONDS));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Assert.assertEquals(0, downloaded.get());
        Assert.assertEquals(0, downloaderCalls.get());
    }

    @Test
    public void downloadSucceedsWhenSha256MatchesApkLikeFile() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        File apk = createApkLikeFile();
        String hash = sha256(apk);
        AtomicInteger downloaderCalls = new AtomicInteger();
        CountDownLatch downloaded = new CountDownLatch(1);
        AtomicInteger failed = new AtomicInteger();
        ApkUpdateManager manager = new ApkUpdateManager(context,
            new ExpectedSha256Resolver(new Sha256SumsUrlResolver(), url -> hash + "  " + ASSET_NAME,
                new Sha256SumsParser()),
            new FakeDownloader(context, downloaderCalls, apk));

        manager.downloadApk(DOWNLOAD_URL, ASSET_NAME, apk.length(), new ApkUpdateManager.DownloadListener() {
            @Override
            public void onDownloaded(File apkFile) {
                downloaded.countDown();
            }

            @Override
            public void onDownloadFailed(String message) {
                failed.incrementAndGet();
            }
        });

        Assert.assertTrue(downloaded.await(5, TimeUnit.SECONDS));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Assert.assertEquals(1, downloaderCalls.get());
        Assert.assertEquals(0, failed.get());
    }

    private ApkUpdateManager.DownloadListener listener(CountDownLatch failed, AtomicInteger downloaded) {
        return new ApkUpdateManager.DownloadListener() {
            @Override
            public void onDownloaded(File apkFile) {
                downloaded.incrementAndGet();
            }

            @Override
            public void onDownloadFailed(String message) {
                Assert.assertTrue(message.contains("SHA-256"));
                failed.countDown();
            }
        };
    }

    private File createApkLikeFile() throws IOException {
        File file = File.createTempFile("test-apk", ".apk");
        byte[] content = new byte[1024 * 1024];
        content[0] = 0x50;
        content[1] = 0x4B;
        content[2] = 0x03;
        content[3] = 0x04;
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(content);
        }
        return file;
    }

    private String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] content = java.nio.file.Files.readAllBytes(file.toPath());
        byte[] hash = digest.digest(content);
        StringBuilder result = new StringBuilder();
        for (byte value : hash) {
            result.append(String.format("%02x", value));
        }
        return result.toString();
    }

    private static final class FakeDownloader extends ApkDownloader {
        private final AtomicInteger calls;
        private final File result;

        private FakeDownloader(Context context, AtomicInteger calls, File result) {
            super(context);
            this.calls = calls;
            this.result = result;
        }

        @Override
        public File download(String downloadUrl, String fileName) {
            calls.incrementAndGet();
            return result;
        }
    }
}
