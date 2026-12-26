package com.termux.app.tdpmconsole;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.termux.app.sessiondefinition.SessionDefinitionDocumentFetcher;
import com.termux.app.sessiondefinition.SessionDefinitionHttpStatusException;
import com.termux.app.sessiondefinition.SessionDefinitionUrlStore;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class TdpmTxtEndpointResponderTest {

    private static final String STORED_URL = "https://host:8443/console.json?k=TOKEN-SECRET-123";
    private static final String TOKEN = "TOKEN-SECRET-123";

    @Test
    public void rejectsMethodsWithoutFetchingOrDiagnosing() {
        String[] methods = {"POST", "post", "PUT", "HEAD", ""};
        for (String method : methods) {
            TestContext context = new TestContext(STORED_URL);
            TdpmTxtHttpResponse response = context.responder().respond(method, "/tdpm.txt");
            assertResponse(response, 405, "Method Not Allowed", "Only GET is served.\n");
            assertTrue(context.fetcher.requestedUrls.isEmpty());
            assertTrue(context.diagnostics.reasons.isEmpty());
            assertTokenAbsent(response, context.diagnostics);
        }
    }

    @Test
    public void rejectsPathsWithoutFetchingOrDiagnosing() {
        String[] paths = {"/", "/other", "tdpm.txt", "/tdpm.txt/", "/TDPM.TXT"};
        for (String path : paths) {
            TestContext context = new TestContext(STORED_URL);
            TdpmTxtHttpResponse response = context.responder().respond("GET", path);
            assertResponse(response, 404, "Not Found", "Not Found.\n");
            assertTrue(context.fetcher.requestedUrls.isEmpty());
            assertTrue(context.diagnostics.reasons.isEmpty());
            assertTokenAbsent(response, context.diagnostics);
        }
    }

    @Test
    public void acceptsQueryOnEndpointPath() {
        TestContext context = new TestContext(STORED_URL);
        context.fetcher.body = "console text\n";
        TdpmTxtHttpResponse response = context.responder().respond("GET", "/tdpm.txt?ignored=value");
        assertResponse(response, 200, "OK", "console text\n");
        assertEquals("https://host:8443/tdpm.txt?k=TOKEN-SECRET-123", context.fetcher.requestedUrls.get(0));
        assertTrue(context.diagnostics.reasons.isEmpty());
        assertTokenAbsent(response, context.diagnostics);
    }

    @Test
    public void reportsMissingStoredUrl() {
        String[] storedUrls = {null, "", "   \t"};
        for (String storedUrl : storedUrls) {
            TestContext context = new TestContext(storedUrl);
            TdpmTxtHttpResponse response = context.responder().respond("GET", "/tdpm.txt");
            assertResponse(response, 503, "Service Unavailable", "No session definition URL is stored.\n");
            assertTrue(context.fetcher.requestedUrls.isEmpty());
            assertEquals(singleton("no-stored-url"), context.diagnostics.reasons);
            assertTokenAbsent(response, context.diagnostics);
        }
    }

    @Test
    public void reportsStoredUrlWithoutAccessToken() {
        TestContext context = new TestContext("https://host:8443/console.json?other=value");
        TdpmTxtHttpResponse response = context.responder().respond("GET", "/tdpm.txt");
        assertResponse(response, 503, "Service Unavailable", "The stored session definition URL has no access token.\n");
        assertTrue(context.fetcher.requestedUrls.isEmpty());
        assertEquals(singleton("no-access-token"), context.diagnostics.reasons);
        assertTokenAbsent(response, context.diagnostics);
    }

    @Test
    public void returnsFetchedBodyWithoutDiagnostics() {
        TestContext context = new TestContext(STORED_URL);
        context.fetcher.body = "line one\nline two\n";
        TdpmTxtHttpResponse response = context.responder().respond("GET", "/tdpm.txt");
        assertResponse(response, 200, "OK", context.fetcher.body);
        assertEquals("text/plain; charset=utf-8", response.contentType());
        assertEquals(singleton("https://host:8443/tdpm.txt?k=TOKEN-SECRET-123"), context.fetcher.requestedUrls);
        assertTrue(context.diagnostics.reasons.isEmpty());
        assertTokenAbsent(response, context.diagnostics);
    }

    @Test
    public void mapsConsoleHttpStatusFailureWithoutLeakingToken() {
        TestContext context = new TestContext(STORED_URL);
        context.fetcher.failure = new SessionDefinitionHttpStatusException(429, "rate limited");
        TdpmTxtHttpResponse response = context.responder().respond("GET", "/tdpm.txt");
        assertResponse(response, 502, "Bad Gateway", "Console returned HTTP 429.\n");
        assertEquals(singleton("console-http-429"), context.diagnostics.reasons);
        assertTokenAbsent(response, context.diagnostics);
    }

    @Test
    public void mapsGenericIoFailureWithoutLeakingToken() {
        TestContext context = new TestContext(STORED_URL);
        context.fetcher.failure = new IOException("connection failed");
        TdpmTxtHttpResponse response = context.responder().respond("GET", "/tdpm.txt");
        assertResponse(response, 502, "Bad Gateway", "Console request failed: IOException.\n");
        assertEquals(singleton("console-request-failed"), context.diagnostics.reasons);
        assertTokenAbsent(response, context.diagnostics);
    }

    private static void assertResponse(TdpmTxtHttpResponse response, int status, String reason, String body) {
        assertEquals(status, response.statusCode());
        assertEquals(reason, response.reasonPhrase());
        assertEquals(body, response.body());
    }

    private static void assertTokenAbsent(TdpmTxtHttpResponse response, RecordingDiagnostics diagnostics) {
        assertFalse(response.body().contains(TOKEN));
        for (String reason : diagnostics.reasons) {
            assertFalse(reason.contains(TOKEN));
        }
    }

    private static List<String> singleton(String value) {
        List<String> values = new ArrayList<>();
        values.add(value);
        return values;
    }

    private static final class TestContext {
        private final FakeUrlStore urlStore;
        private final RecordingFetcher fetcher = new RecordingFetcher();
        private final RecordingDiagnostics diagnostics = new RecordingDiagnostics();

        private TestContext(String storedUrl) {
            urlStore = new FakeUrlStore(storedUrl);
        }

        private TdpmTxtEndpointResponder responder() {
            return new TdpmTxtEndpointResponder(urlStore, fetcher, diagnostics);
        }
    }

    private static final class FakeUrlStore implements SessionDefinitionUrlStore {
        private String storedUrl;

        private FakeUrlStore(String storedUrl) {
            this.storedUrl = storedUrl;
        }

        @Override
        public String getStoredUrl() {
            return storedUrl;
        }

        @Override
        public void setStoredUrl(String url) {
            storedUrl = url;
        }
    }

    private static final class RecordingFetcher implements SessionDefinitionDocumentFetcher {
        private final List<String> requestedUrls = new ArrayList<>();
        private String body = "";
        private IOException failure;

        @Override
        public String fetch(String url) throws IOException {
            requestedUrls.add(url);
            if (failure != null) {
                throw failure;
            }
            return body;
        }
    }

    private static final class RecordingDiagnostics implements TdpmTxtEndpointDiagnosticsRecorder {
        private final List<String> reasons = new ArrayList<>();

        @Override
        public void recordFailure(String reason) {
            reasons.add(reason);
        }
    }
}
