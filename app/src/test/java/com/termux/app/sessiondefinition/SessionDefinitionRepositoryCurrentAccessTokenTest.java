package com.termux.app.sessiondefinition;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowLooper;

import android.os.Looper;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import java.util.List;

import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
public class SessionDefinitionRepositoryCurrentAccessTokenTest {

    private static final String STORED_URL = "https://console.example.test:9443/in-tmux-by-human/alpha.v3.json?k=OLD";
    private static final String INDEX_JSON = "{\"version\":4,\"projects\":[]}";

    private static volatile String servedCurrentAccessToken;
    private static final List<String> servedUrls = new ArrayList<>();

    static {
        URL.setURLStreamHandlerFactory(protocol -> "https".equals(protocol) ? new URLStreamHandler() {
            @Override
            protected URLConnection openConnection(URL url) {
                return new ServedHttpsConnection(url);
            }
        } : null);
    }

    private static final class ServedHttpsConnection extends HttpURLConnection {

        ServedHttpsConnection(URL url) {
            super(url);
        }

        @Override
        public void connect() {
        }

        @Override
        public void disconnect() {
        }

        @Override
        public boolean usingProxy() {
            return false;
        }

        @Override
        public int getResponseCode() {
            synchronized (servedUrls) {
                servedUrls.add(url.toString());
            }
            return HTTP_OK;
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(INDEX_JSON.getBytes(StandardCharsets.UTF_8));
        }

        @Override
        public String getHeaderField(String name) {
            return SessionDefinitionAccessTokenRotation.CURRENT_ACCESS_TOKEN_HEADER.equalsIgnoreCase(name)
                ? servedCurrentAccessToken : null;
        }
    }

    private static final class InMemoryUrlStore implements SessionDefinitionUrlStore {

        private volatile String storedUrl = STORED_URL;

        @Override
        public String getStoredUrl() {
            return storedUrl;
        }

        @Override
        public void setStoredUrl(String url) {
            storedUrl = url;
        }
    }

    private static final class RecordingSwitchRecorder implements SessionDefinitionAccessTokenSwitchRecorder {
        int recordCount;
        String oldUrl;
        String newUrl;

        @Override
        public void record(String oldUrl, String newUrl) {
            this.oldUrl = oldUrl;
            this.newUrl = newUrl;
            recordCount++;
        }
    }

    @Test
    public void loadingThroughTheRepositoryPersistsTheCurrentAccessTokenIntoTheStore() throws Exception {
        servedCurrentAccessToken = "NEW";
        InMemoryUrlStore store = new InMemoryUrlStore();
        SessionDefinitionRepository repository = new SessionDefinitionRepository(store);
        CountDownLatch loadedLatch = new CountDownLatch(1);

        repository.load(STORED_URL, loadedLatch::countDown);
        long deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(20);
        while (loadedLatch.getCount() > 0 && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle();
            loadedLatch.await(10, TimeUnit.MILLISECONDS);
        }

        Assert.assertEquals(0, loadedLatch.getCount());
        Assert.assertEquals("https://console.example.test:9443/in-tmux-by-human/alpha.v3.json?k=NEW", store.getStoredUrl());
    }

    @Test
    public void subsequentForcedLoadUsesTheRotatedStoredUrlAndRecordsTheSwitch() throws Exception {
        synchronized (servedUrls) {
            servedUrls.clear();
        }
        servedCurrentAccessToken = "NEW";
        InMemoryUrlStore store = new InMemoryUrlStore();
        RecordingSwitchRecorder recorder = new RecordingSwitchRecorder();
        SessionDefinitionRepository repository = new SessionDefinitionRepository(store, recorder);
        CountDownLatch firstLoaded = new CountDownLatch(1);

        repository.load(STORED_URL, firstLoaded::countDown);
        await(firstLoaded);

        String rotatedUrl = "https://console.example.test:9443/in-tmux-by-human/alpha.v3.json?k=NEW";
        Assert.assertEquals(rotatedUrl, store.getStoredUrl());
        Assert.assertEquals(1, recorder.recordCount);
        Assert.assertEquals(STORED_URL, recorder.oldUrl);
        Assert.assertEquals(rotatedUrl, recorder.newUrl);

        CountDownLatch secondLoaded = new CountDownLatch(1);
        repository.loadForRebuild(rotatedUrl, true, result -> secondLoaded.countDown(),
            exception -> secondLoaded.countDown());
        await(secondLoaded);

        synchronized (servedUrls) {
            Assert.assertEquals(2, servedUrls.size());
            Assert.assertEquals(STORED_URL, servedUrls.get(0));
            Assert.assertEquals(rotatedUrl, servedUrls.get(1));
        }
    }

    private static void await(CountDownLatch latch) throws Exception {
        long deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(20);
        while (latch.getCount() > 0 && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle();
            latch.await(10, TimeUnit.MILLISECONDS);
        }
        Assert.assertEquals(0, latch.getCount());
    }
}
