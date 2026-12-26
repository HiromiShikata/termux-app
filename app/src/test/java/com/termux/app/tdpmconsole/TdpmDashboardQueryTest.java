package com.termux.app.tdpmconsole;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.termux.app.sessiondefinition.SessionDefinitionDocumentFetcher;
import com.termux.app.sessiondefinition.SessionDefinitionHttpStatusException;
import com.termux.app.sessiondefinition.SessionDefinitionUrlStore;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class TdpmDashboardQueryTest {

    private static final String TASKER_PACKAGE = "net.dinglisch.android.taskerm";
    private static final String SECRET = "TOKEN-SECRET-123";

    @Test
    public void deniesNonTaskerCallersWithoutFetching() {
        Object[][] cases = {
                {null, "caller-denied"},
                {"com.termux", "caller-denied"},
                {"NET.DINGLISCH.ANDROID.TASKERM", "caller-denied"}
        };

        for (Object[] testCase : cases) {
            RecordingFetcher fetcher = new RecordingFetcher("body", null);
            RecordingDiagnostics diagnostics = new RecordingDiagnostics();
            TdpmDashboardQuery query = newQuery(null, fetcher, diagnostics);

            SecurityException exception = assertThrows(
                    SecurityException.class, () -> query.readBody((String) testCase[0]));

            assertNoSecret(exception);
            assertEquals(0, fetcher.requestedUrls.size());
            assertEquals(Arrays.asList(testCase[1]), diagnostics.reasons);
            assertNoSecret(diagnostics.reasons);
        }
    }

    @Test
    public void reportsMissingStoredUrl() {
        Object[][] cases = {{null}, {"   "}};

        for (Object[] testCase : cases) {
            RecordingFetcher fetcher = new RecordingFetcher("body", null);
            RecordingDiagnostics diagnostics = new RecordingDiagnostics();
            TdpmDashboardQuery query = newQuery((String) testCase[0], fetcher, diagnostics);

            TdpmDashboardUnavailableException exception = assertThrows(
                    TdpmDashboardUnavailableException.class, () -> query.readBody(TASKER_PACKAGE));

            assertEquals("no-stored-url", exception.getMessage());
            assertNoSecret(exception);
            assertEquals(0, fetcher.requestedUrls.size());
            assertEquals(Arrays.asList("no-stored-url"), diagnostics.reasons);
            assertNoSecret(diagnostics.reasons);
        }
    }

    @Test
    public void reportsMissingAccessToken() {
        RecordingFetcher fetcher = new RecordingFetcher("body", null);
        RecordingDiagnostics diagnostics = new RecordingDiagnostics();
        TdpmDashboardQuery query = newQuery(
                "https://console.example.test:9443/in-tmux-by-human/alpha.v3.json", fetcher, diagnostics);

        TdpmDashboardUnavailableException exception = assertThrows(
                TdpmDashboardUnavailableException.class, () -> query.readBody(TASKER_PACKAGE));

        assertEquals("no-access-token", exception.getMessage());
        assertNoSecret(exception);
        assertEquals(0, fetcher.requestedUrls.size());
        assertEquals(Arrays.asList("no-access-token"), diagnostics.reasons);
        assertNoSecret(diagnostics.reasons);
    }

    @Test
    public void fetchesDashboardWithTheStoredUrlHostAndToken() {
        RecordingFetcher fetcher = new RecordingFetcher("dashboard body", null);
        RecordingDiagnostics diagnostics = new RecordingDiagnostics();
        TdpmDashboardQuery query = newQuery(
                "https://console.example.test:9443/in-tmux-by-human/alpha.v3.json?k=" + SECRET,
                fetcher,
                diagnostics);

        assertEquals("dashboard body", query.readBody(TASKER_PACKAGE));
        assertEquals(
                Arrays.asList("https://console.example.test:9443/tdpm.txt?k=" + SECRET),
                fetcher.requestedUrls);
        assertEquals(0, diagnostics.reasons.size());
        assertNoSecret(diagnostics.reasons);
    }

    @Test
    public void mapsConsoleHttpStatusFailure() {
        RecordingFetcher fetcher = new RecordingFetcher(
                null, new SessionDefinitionHttpStatusException(503, "status"));
        RecordingDiagnostics diagnostics = new RecordingDiagnostics();
        TdpmDashboardQuery query = newQuery(
                "https://console.example.test:9443/in-tmux-by-human/alpha.v3.json?k=" + SECRET,
                fetcher,
                diagnostics);

        TdpmDashboardUnavailableException exception = assertThrows(
                TdpmDashboardUnavailableException.class, () -> query.readBody(TASKER_PACKAGE));

        assertEquals("console-http-503", exception.getMessage());
        assertNoSecret(exception);
        assertEquals(Arrays.asList("console-http-503"), diagnostics.reasons);
        assertNoSecret(diagnostics.reasons);
    }

    @Test
    public void mapsConsoleRequestFailure() {
        RecordingFetcher fetcher = new RecordingFetcher(
                null, new IOException("network down with " + SECRET + " in text"));
        RecordingDiagnostics diagnostics = new RecordingDiagnostics();
        TdpmDashboardQuery query = newQuery(
                "https://console.example.test:9443/in-tmux-by-human/alpha.v3.json?k=" + SECRET,
                fetcher,
                diagnostics);

        TdpmDashboardUnavailableException exception = assertThrows(
                TdpmDashboardUnavailableException.class, () -> query.readBody(TASKER_PACKAGE));

        assertEquals("console-request-failed", exception.getMessage());
        assertNoSecret(exception);
        assertEquals(Arrays.asList("console-request-failed"), diagnostics.reasons);
        assertNoSecret(diagnostics.reasons);
    }

    private static TdpmDashboardQuery newQuery(
            String storedUrl, RecordingFetcher fetcher, RecordingDiagnostics diagnostics) {
        return new TdpmDashboardQuery(new InMemoryUrlStore(storedUrl), fetcher, diagnostics);
    }

    private static void assertNoSecret(Throwable throwable) {
        assertEquals(false, throwable.toString().contains(SECRET));
        assertEquals(false, throwable.getMessage() != null && throwable.getMessage().contains(SECRET));
    }

    private static void assertNoSecret(List<String> values) {
        for (String value : values) {
            assertEquals(false, value.contains(SECRET));
        }
    }

    private static final class InMemoryUrlStore implements SessionDefinitionUrlStore {

        private String storedUrl;

        private InMemoryUrlStore(String storedUrl) {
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

        private final String body;
        private final IOException failure;
        private final List<String> requestedUrls = new ArrayList<>();

        private RecordingFetcher(String body, IOException failure) {
            this.body = body;
            this.failure = failure;
        }

        @Override
        public String fetch(String url) throws IOException {
            requestedUrls.add(url);
            if (failure != null) {
                throw failure;
            }
            return body;
        }
    }

    private static final class RecordingDiagnostics implements TdpmDashboardDiagnosticsRecorder {

        private final List<String> reasons = new ArrayList<>();

        @Override
        public void recordFailure(String reason) {
            reasons.add(reason);
        }
    }
}
