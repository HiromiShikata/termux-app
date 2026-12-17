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

import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
public class SessionDefinitionRepositoryCurrentAccessTokenTest {

    private static final String STORED_URL = "https://console.example.test:9443/in-tmux-by-human/alpha.v3.json?k=OLD";
    private static final String INDEX_JSON = "{\"version\":4,\"projects\":[]}";

    private static volatile String servedCurrentAccessToken;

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
}
