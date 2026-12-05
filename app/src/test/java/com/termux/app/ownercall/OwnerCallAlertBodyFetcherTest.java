package com.termux.app.ownercall;

import androidx.annotation.NonNull;

import org.junit.Assert;
import org.junit.Test;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class OwnerCallAlertBodyFetcherTest {

    private static final String SESSION_NAME =
        "https://github.com/example-owner/example-repo/issues/1";
    private static final String OTHER_SESSION_NAME =
        "https://github.com/other-owner/other-repo/issues/2";
    private static final String FILE_URL =
        "https://calls.example.test/call-to-user/project/one.yaml?k=secret-token";
    private static final long ALERTED_AT_MILLIS = 1_752_394_800_000L;

    @Test
    public void fetchSchedulesTheFirstAttemptWithoutCallingTransportInline() {
        RecordingTransport transport = new RecordingTransport();
        RecordingScheduler scheduler = new RecordingScheduler();
        RecordingListener listener = new RecordingListener();

        new OwnerCallAlertBodyFetcher(transport, scheduler)
            .fetch(SESSION_NAME, FILE_URL, ALERTED_AT_MILLIS, listener);

        Assert.assertEquals(1, scheduler.pendingCount());
        Assert.assertEquals(0L, scheduler.delays.get(0).longValue());
        Assert.assertTrue(transport.urls.isEmpty());
        Assert.assertTrue(listener.failures.isEmpty());
    }

    @Test
    public void successOnTheFirstAttemptStopsWithoutAnotherSchedule() {
        RecordingTransport transport = new RecordingTransport();
        transport.responses.add(document(SESSION_NAME, "body"));
        RecordingScheduler scheduler = new RecordingScheduler();
        RecordingListener listener = new RecordingListener();
        OwnerCallAlertBodyFetcher fetcher = new OwnerCallAlertBodyFetcher(transport, scheduler);

        fetcher.fetch(SESSION_NAME, FILE_URL, ALERTED_AT_MILLIS, listener);
        scheduler.runNext();

        Assert.assertEquals(1, listener.bodies.size());
        Assert.assertEquals("body", listener.bodies.get(0));
        Assert.assertTrue(listener.failures.isEmpty());
        Assert.assertEquals(0, scheduler.pendingCount());
    }

    @Test
    public void missingBodyRetriesAfterTheConfiguredDelayAndUsesAppendedBody() {
        RecordingTransport transport = new RecordingTransport();
        transport.responses.add("");
        transport.responses.add(document(SESSION_NAME, "appended body"));
        RecordingScheduler scheduler = new RecordingScheduler();
        RecordingListener listener = new RecordingListener();
        OwnerCallAlertBodyFetcher fetcher = new OwnerCallAlertBodyFetcher(transport, scheduler);

        fetcher.fetch(SESSION_NAME, FILE_URL, ALERTED_AT_MILLIS, listener);
        scheduler.runNext();

        Assert.assertEquals(1, listener.failures.size());
        Assert.assertTrue(listener.failures.get(0).contains("no call at or after the alert time"));
        Assert.assertTrue(listener.retryFlags.get(0));
        Assert.assertEquals(1, scheduler.pendingCount());
        Assert.assertEquals(OwnerCallAlertBodyFetcher.RETRY_INTERVAL_MILLIS,
            scheduler.delays.get(1).longValue());

        scheduler.runNext();
        Assert.assertEquals("appended body", listener.bodies.get(0));
        Assert.assertEquals(2, transport.urls.size());
    }

    @Test
    public void anIOExceptionIsReportedAndRetried() {
        RecordingTransport transport = new RecordingTransport();
        transport.responses.add(new IOException("connection failed"));
        RecordingScheduler scheduler = new RecordingScheduler();
        RecordingListener listener = new RecordingListener();

        new OwnerCallAlertBodyFetcher(transport, scheduler)
            .fetch(SESSION_NAME, FILE_URL, ALERTED_AT_MILLIS, listener);
        scheduler.runNext();

        Assert.assertTrue(listener.failures.get(0).contains("connection failed"));
        Assert.assertTrue(listener.retryFlags.get(0));
        Assert.assertEquals(1, scheduler.pendingCount());
    }

    @Test
    public void aRuntimeExceptionIsReportedAndRetriedWithoutEscapingTheAttempt() {
        RecordingTransport transport = new RecordingTransport();
        transport.responses.add(new IllegalStateException("synthetic failure"));
        RecordingScheduler scheduler = new RecordingScheduler();
        RecordingListener listener = new RecordingListener();

        new OwnerCallAlertBodyFetcher(transport, scheduler)
            .fetch(SESSION_NAME, FILE_URL, ALERTED_AT_MILLIS, listener);
        scheduler.runNext();

        Assert.assertTrue(listener.failures.get(0).contains("synthetic failure"));
        Assert.assertTrue(listener.retryFlags.get(0));
        Assert.assertEquals(1, scheduler.pendingCount());
        Assert.assertEquals(OwnerCallAlertBodyFetcher.RETRY_INTERVAL_MILLIS,
            scheduler.delays.get(1).longValue());
    }

    @Test
    public void maximumAttemptsEndWithANonRetryingFailure() {
        RecordingTransport transport = new RecordingTransport();
        for (int attempt = 0; attempt < OwnerCallAlertBodyFetcher.MAXIMUM_ATTEMPTS; attempt++) {
            transport.responses.add(new IOException("failed"));
        }
        RecordingScheduler scheduler = new RecordingScheduler();
        RecordingListener listener = new RecordingListener();

        new OwnerCallAlertBodyFetcher(transport, scheduler)
            .fetch(SESSION_NAME, FILE_URL, ALERTED_AT_MILLIS, listener);
        while (scheduler.pendingCount() > 0) {
            scheduler.runNext();
        }

        Assert.assertEquals(OwnerCallAlertBodyFetcher.MAXIMUM_ATTEMPTS, listener.failures.size());
        Assert.assertFalse(listener.retryFlags.get(listener.retryFlags.size() - 1));
        Assert.assertTrue(listener.bodies.isEmpty());
        Assert.assertEquals(0, scheduler.pendingCount());
    }

    @Test
    public void failureMessageDescribesTheAttemptSessionAndURLWithoutTheToken() {
        RecordingTransport transport = new RecordingTransport();
        transport.responses.add(new IOException("failed"));
        RecordingScheduler scheduler = new RecordingScheduler();
        RecordingListener listener = new RecordingListener();

        new OwnerCallAlertBodyFetcher(transport, scheduler)
            .fetch(SESSION_NAME, FILE_URL, ALERTED_AT_MILLIS, listener);
        scheduler.runNext();

        String message = listener.failures.get(0);
        Assert.assertTrue(message.contains(SESSION_NAME));
        Assert.assertTrue(message.contains("attempt 1 of 6"));
        Assert.assertTrue(message.contains("https://calls.example.test/call-to-user/project/one.yaml"));
        Assert.assertFalse(message.contains("secret-token"));
    }

    @Test
    public void aLaterFetchForTheSameSessionSupersedesTheEarlierAttempt() {
        RecordingTransport transport = new RecordingTransport();
        transport.responses.add(document(SESSION_NAME, "current"));
        RecordingScheduler scheduler = new RecordingScheduler();
        RecordingListener staleListener = new RecordingListener();
        RecordingListener currentListener = new RecordingListener();
        OwnerCallAlertBodyFetcher fetcher = new OwnerCallAlertBodyFetcher(transport, scheduler);

        fetcher.fetch(SESSION_NAME, FILE_URL, ALERTED_AT_MILLIS, staleListener);
        fetcher.fetch(SESSION_NAME, FILE_URL, ALERTED_AT_MILLIS, currentListener);
        scheduler.runNext();

        Assert.assertTrue(transport.urls.isEmpty());
        Assert.assertTrue(staleListener.bodies.isEmpty());
        Assert.assertTrue(staleListener.failures.isEmpty());

        scheduler.runNext();
        Assert.assertEquals(1, transport.urls.size());
        Assert.assertEquals("current", currentListener.bodies.get(0));
    }

    @Test
    public void fetchesForDifferentSessionsRemainIndependent() {
        RecordingTransport transport = new RecordingTransport();
        transport.responses.add(document(SESSION_NAME, "first"));
        transport.responses.add(document(OTHER_SESSION_NAME, "second"));
        RecordingScheduler scheduler = new RecordingScheduler();
        RecordingListener firstListener = new RecordingListener();
        RecordingListener secondListener = new RecordingListener();
        OwnerCallAlertBodyFetcher fetcher = new OwnerCallAlertBodyFetcher(transport, scheduler);

        fetcher.fetch(SESSION_NAME, FILE_URL, ALERTED_AT_MILLIS, firstListener);
        fetcher.fetch(OTHER_SESSION_NAME, FILE_URL + "-other", ALERTED_AT_MILLIS, secondListener);
        scheduler.runNext();
        scheduler.runNext();

        Assert.assertEquals("first", firstListener.bodies.get(0));
        Assert.assertEquals("second", secondListener.bodies.get(0));
    }

    @Test
    public void resolverFailureRetriesAndThenFetchesTheResolvedURL() {
        RecordingTransport transport = new RecordingTransport();
        transport.responses.add(document(SESSION_NAME, "resolved body"));
        RecordingScheduler scheduler = new RecordingScheduler();
        RecordingListener listener = new RecordingListener();
        RecordingResolver resolver = new RecordingResolver(
            new IOException("synthetic index failure"), FILE_URL);

        new OwnerCallAlertBodyFetcher(transport, scheduler)
            .fetch(SESSION_NAME, resolver, ALERTED_AT_MILLIS, listener);
        scheduler.runNext();

        Assert.assertEquals(1, resolver.attempts);
        Assert.assertTrue(transport.urls.isEmpty());
        Assert.assertTrue(listener.failures.get(0).contains(SESSION_NAME));
        Assert.assertTrue(listener.failures.get(0).contains("attempt 1 of 6"));
        Assert.assertTrue(listener.failures.get(0).contains("synthetic index failure"));
        Assert.assertTrue(listener.retryFlags.get(0));
        Assert.assertEquals(OwnerCallAlertBodyFetcher.RETRY_INTERVAL_MILLIS,
            scheduler.delays.get(1).longValue());

        scheduler.runNext();
        Assert.assertEquals(1, transport.urls.size());
        Assert.assertEquals(FILE_URL, transport.urls.get(0));
        Assert.assertEquals("resolved body", listener.bodies.get(0));
    }

    @Test
    public void resolverFailureOnEveryAttemptStopsAtTheMaximum() {
        RecordingTransport transport = new RecordingTransport();
        RecordingScheduler scheduler = new RecordingScheduler();
        RecordingListener listener = new RecordingListener();
        RecordingResolver resolver = new RecordingResolver();

        new OwnerCallAlertBodyFetcher(transport, scheduler)
            .fetch(SESSION_NAME, resolver, ALERTED_AT_MILLIS, listener);
        while (scheduler.pendingCount() > 0) scheduler.runNext();

        Assert.assertEquals(OwnerCallAlertBodyFetcher.MAXIMUM_ATTEMPTS, resolver.attempts);
        Assert.assertEquals(OwnerCallAlertBodyFetcher.MAXIMUM_ATTEMPTS, listener.failures.size());
        Assert.assertFalse(listener.retryFlags.get(listener.retryFlags.size() - 1));
        Assert.assertTrue(listener.bodies.isEmpty());
        Assert.assertTrue(transport.urls.isEmpty());
        Assert.assertEquals(0, scheduler.pendingCount());
    }

    @Test
    public void uncheckedResolverFailureIsReportedAndRetried() {
        RecordingTransport transport = new RecordingTransport();
        RecordingScheduler scheduler = new RecordingScheduler();
        RecordingListener listener = new RecordingListener();

        new OwnerCallAlertBodyFetcher(transport, scheduler)
            .fetch(SESSION_NAME, () -> { throw new IllegalStateException("synthetic resolver failure"); },
                ALERTED_AT_MILLIS, listener);
        scheduler.runNext();

        Assert.assertTrue(listener.failures.get(0).contains(SESSION_NAME));
        Assert.assertTrue(listener.failures.get(0).contains("attempt 1 of 6"));
        Assert.assertTrue(listener.failures.get(0).contains("synthetic resolver failure"));
        Assert.assertTrue(listener.retryFlags.get(0));
        Assert.assertTrue(transport.urls.isEmpty());
        Assert.assertEquals(OwnerCallAlertBodyFetcher.RETRY_INTERVAL_MILLIS,
            scheduler.delays.get(1).longValue());
    }

    @Test
    public void resolverFetchSupersedesAnEarlierResolverFetch() {
        RecordingTransport transport = new RecordingTransport();
        transport.responses.add(document(SESSION_NAME, "current"));
        RecordingScheduler scheduler = new RecordingScheduler();
        RecordingListener staleListener = new RecordingListener();
        RecordingListener currentListener = new RecordingListener();
        RecordingResolver staleResolver = new RecordingResolver(FILE_URL);
        RecordingResolver currentResolver = new RecordingResolver(FILE_URL);
        OwnerCallAlertBodyFetcher fetcher = new OwnerCallAlertBodyFetcher(transport, scheduler);

        fetcher.fetch(SESSION_NAME, staleResolver, ALERTED_AT_MILLIS, staleListener);
        fetcher.fetch(SESSION_NAME, currentResolver, ALERTED_AT_MILLIS, currentListener);
        scheduler.runNext();

        Assert.assertEquals(0, staleResolver.attempts);
        Assert.assertTrue(staleListener.failures.isEmpty());
        Assert.assertTrue(staleListener.bodies.isEmpty());
        Assert.assertTrue(transport.urls.isEmpty());

        scheduler.runNext();
        Assert.assertEquals(1, currentResolver.attempts);
        Assert.assertEquals("current", currentListener.bodies.get(0));
    }

    @Test
    public void laterFetchDoesNotRedeliverThePreviouslyDeliveredCall() {
        RecordingTransport transport = new RecordingTransport();
        transport.responses.add(documentAt(SESSION_NAME, "2025-07-13T08:20:00Z", "old"));
        transport.responses.add(documentAt(SESSION_NAME, "2025-07-13T08:20:00Z", "old"));
        transport.responses.add(documentAt(SESSION_NAME, "2025-07-13T08:21:00Z", "new"));
        RecordingScheduler scheduler = new RecordingScheduler();
        RecordingListener firstListener = new RecordingListener();
        RecordingListener secondListener = new RecordingListener();
        OwnerCallAlertBodyFetcher fetcher = new OwnerCallAlertBodyFetcher(transport, scheduler);

        fetcher.fetch(SESSION_NAME, FILE_URL, ALERTED_AT_MILLIS, firstListener);
        scheduler.runNext();
        fetcher.fetch(SESSION_NAME, FILE_URL, ALERTED_AT_MILLIS, secondListener);
        scheduler.runNext();

        Assert.assertTrue(secondListener.bodies.isEmpty());
        Assert.assertTrue(secondListener.retryFlags.get(0));
        scheduler.runNext();
        Assert.assertEquals(java.util.Collections.singletonList("new"), secondListener.bodies);
    }

    private static String document(String sessionName, String body) {
        return documentAt(sessionName, "2025-07-13T08:20:00Z", body);
    }

    private static String documentAt(String sessionName, String calledAt, String body) {
        return "---\n"
            + "sessionName: \"" + sessionName.replace("https://", "https_//").replace("github.com", "github_com") + "\"\n"
            + "calledAt: \"" + calledAt + "\"\n"
            + "body: |2\n  " + body + "\n";
    }

    private static final class RecordingScheduler implements OwnerCallAlertBodyFetcher.AttemptScheduler {
        final Deque<Runnable> attempts = new ArrayDeque<>();
        final List<Long> delays = new ArrayList<>();

        @Override
        public void schedule(@NonNull Runnable attempt, long delayMillis) {
            attempts.add(attempt);
            delays.add(delayMillis);
        }

        int pendingCount() {
            return attempts.size();
        }

        void runNext() {
            attempts.removeFirst().run();
        }
    }

    private static final class RecordingTransport implements OwnerCallFileTransport {
        final List<Object> responses = new ArrayList<>();
        final List<String> urls = new ArrayList<>();

        @NonNull
        @Override
        public String fetch(@NonNull String url) throws IOException {
            urls.add(url);
            Object response = responses.remove(0);
            if (response instanceof IOException) {
                throw (IOException) response;
            }
            if (response instanceof RuntimeException) {
                throw (RuntimeException) response;
            }
            return (String) response;
        }

        @Override
        public void delete(@NonNull String url) {
        }
    }

    private static final class RecordingResolver implements OwnerCallAlertBodyFetcher.FileUrlResolver {
        final List<Object> responses = new ArrayList<>();
        int attempts;

        RecordingResolver(Object... responses) {
            for (Object response : responses) this.responses.add(response);
        }

        @NonNull
        @Override
        public String resolve() throws IOException {
            attempts++;
            if (responses.isEmpty()) throw new IOException("synthetic index failure");
            Object response = responses.remove(0);
            if (response instanceof IOException) throw (IOException) response;
            if (response instanceof RuntimeException) throw (RuntimeException) response;
            return (String) response;
        }
    }

    private static final class RecordingListener implements OwnerCallAlertBodyFetcher.Listener {
        final List<String> bodies = new ArrayList<>();
        final List<String> failures = new ArrayList<>();
        final List<Boolean> retryFlags = new ArrayList<>();

        @Override
        public void onBodyFetched(@NonNull String body) {
            bodies.add(body);
        }

        @Override
        public void onAttemptFailed(@NonNull String errorLogMessage, boolean willRetry) {
            failures.add(errorLogMessage);
            retryFlags.add(willRetry);
        }
    }
}
