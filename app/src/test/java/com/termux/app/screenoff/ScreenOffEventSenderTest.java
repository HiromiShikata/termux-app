package com.termux.app.screenoff;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class ScreenOffEventSenderTest {

    private static final String SESSION_URL = "https://console.example.com:9980/in-tmux-by-human/index.v3.json?k=session-token";
    private static final String CONFIG_URL = "https://console.example.com:9980/in-tmux-by-human/screen-off-receiver.json";
    private static final String CONFIG_ONE = "{\"version\":1,\"endpointUrl\":\"https://receiver.example.com/api/screen-off\","
        + "\"bearerToken\":\"bearer-one\"}";
    private static final String CONFIG_TWO = "{\"version\":1,\"endpointUrl\":\"https://receiver.example.com/api/screen-off\","
        + "\"bearerToken\":\"bearer-two\"}";

    @Test
    public void fetchesOnceAndCachesConfigAcrossSends() throws Exception {
        FakeClient client = new FakeClient(CONFIG_ONE, 204, 204);
        ScreenOffEventSender sender = new ScreenOffEventSender(client, () -> SESSION_URL);

        sender.send(1L);
        sender.send(2L);

        assertEquals(1, client.fetchCount);
        assertEquals(2, client.posted.size());
        assertEquals(CONFIG_URL, client.fetchUrls.get(0));
        assertEquals("session-token", client.fetchHeaders.get(0).get("x-pv-token"));
    }

    @Test
    public void a401RefetchesAndPostsOnceWithTheRotatedConfig() throws Exception {
        FakeClient client = new FakeClient(CONFIG_ONE, 401, 200);
        client.nextConfig = CONFIG_TWO;
        ScreenOffEventSender sender = new ScreenOffEventSender(client, () -> SESSION_URL);

        sender.send(1L);

        assertEquals(2, client.fetchCount);
        assertEquals(2, client.posted.size());
        assertEquals("Bearer bearer-two", client.posted.get(1).getHeaders().get("Authorization"));
    }

    @Test
    public void aSecond401ThrowsAndDoesNotRetryAgain() {
        FakeClient client = new FakeClient(CONFIG_ONE, 401, 401, 200);
        ScreenOffEventSender sender = new ScreenOffEventSender(client, () -> SESSION_URL);

        IOException error = assertThrows(IOException.class, () -> sender.send(1L));

        assertEquals(2, client.fetchCount);
        assertEquals(2, client.posted.size());
        org.junit.Assert.assertTrue(error.getMessage().contains("401"));
    }

    @Test
    public void aNonSuccessStatusNamesTheStatus() {
        FakeClient client = new FakeClient(CONFIG_ONE, 500);
        ScreenOffEventSender sender = new ScreenOffEventSender(client, () -> SESSION_URL);

        IOException error = assertThrows(IOException.class, () -> sender.send(1L));

        org.junit.Assert.assertTrue(error.getMessage().contains("500"));
    }

    @Test
    public void fetchFailurePropagates() {
        FakeClient client = new FakeClient(CONFIG_ONE, 200);
        IOException expected = new IOException("fetch failed");
        client.fetchFailure = expected;
        ScreenOffEventSender sender = new ScreenOffEventSender(client, () -> SESSION_URL);

        IOException actual = assertThrows(IOException.class, () -> sender.send(1L));

        assertEquals(expected, actual);
    }

    @Test
    public void postFailurePropagates() {
        FakeClient client = new FakeClient(CONFIG_ONE, 200);
        IOException expected = new IOException("post failed");
        client.postFailure = expected;
        ScreenOffEventSender sender = new ScreenOffEventSender(client, () -> SESSION_URL);

        IOException actual = assertThrows(IOException.class, () -> sender.send(1L));

        assertEquals(expected, actual);
    }

    @Test
    public void emptySessionUrlIsRejectedBeforeFetching() {
        FakeClient client = new FakeClient(CONFIG_ONE, 200);
        ScreenOffEventSender sender = new ScreenOffEventSender(client, () -> "");

        assertThrows(IllegalArgumentException.class, () -> sender.send(1L));
        assertEquals(0, client.fetchCount);
    }

    private static final class FakeClient implements ScreenOffHttpClient {
        private final String firstConfig;
        private final Deque<Integer> statuses = new ArrayDeque<>();
        private final List<ScreenOffEventRequest> posted = new ArrayList<>();
        private final List<String> fetchUrls = new ArrayList<>();
        private final List<Map<String, String>> fetchHeaders = new ArrayList<>();
        private String nextConfig;
        private IOException fetchFailure;
        private IOException postFailure;
        private int fetchCount;

        private FakeClient(String config, int... responseStatuses) {
            firstConfig = config;
            nextConfig = config;
            for (int status : responseStatuses) statuses.add(status);
        }

        @Override
        public String fetchConfig(String url, Map<String, String> headers) throws IOException {
            if (fetchFailure != null) throw fetchFailure;
            fetchCount++;
            fetchUrls.add(url);
            fetchHeaders.add(headers);
            String result = fetchCount == 1 ? firstConfig : nextConfig;
            return result;
        }

        @Override
        public int postEvent(ScreenOffEventRequest request) throws IOException {
            if (postFailure != null) throw postFailure;
            posted.add(request);
            return statuses.removeFirst();
        }
    }
}
